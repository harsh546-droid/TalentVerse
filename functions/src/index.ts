import * as admin from "firebase-admin";
import { getFirestore, FieldValue, Timestamp } from "firebase-admin/firestore";
import { onCall, HttpsError, CallableRequest } from "firebase-functions/v2/https";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { logger } from "firebase-functions";

const app = admin.initializeApp();

/**
 * Authoritative named Firestore database ID for TalentVerse.
 * Must match `R.string.firestore_database_id` and `firebase.json`.
 */
const DATABASE_ID = "ai-studio-android-talentve-7971ecf6-fba5-4a70-96d5-b3e269713e96";
const db = getFirestore(app, DATABASE_ID);
const messaging = admin.messaging(app);

const VERIFIED_OWNER_EMAIL = "harshmahato150@gmail.com";
const ID_PATTERN = /^[a-zA-Z0-9_-]{1,128}$/;

function assertAuthenticated(request: CallableRequest): { uid: string; email?: string; emailVerified: boolean; adminClaim: boolean } {
  if (!request.auth || !request.auth.uid) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  return {
    uid: request.auth.uid,
    email: typeof request.auth.token.email === "string" ? request.auth.token.email : undefined,
    emailVerified: request.auth.token.email_verified === true,
    adminClaim: request.auth.token.admin === true,
  };
}

/**
 * Server-side zero-trust admin verification matching `firestore.rules`.
 * Checks Firebase Auth custom claim `admin === true`, verified owner email,
 * or active `/admins/{uid}` marker document.
 */
async function requireVerifiedAdmin(request: CallableRequest): Promise<string> {
  const caller = assertAuthenticated(request);
  if (caller.adminClaim) return caller.uid;
  if (caller.email === VERIFIED_OWNER_EMAIL && caller.emailVerified) return caller.uid;

  const adminDoc = await db.collection("admins").doc(caller.uid).get();
  if (adminDoc.exists && adminDoc.data()?.active === true) {
    return caller.uid;
  }

  throw new HttpsError("permission-denied", "Verified TalentVerse admin privileges are required.");
}

function channelIdForNotificationType(type: string): string {
  switch (type) {
    case "NEW_COMPETITION":
    case "DEADLINE":
      return "talentverse_competitions";
    case "REGISTRATION":
    case "SUBMISSION":
    case "SUBMISSION_REVIEW":
      return "talentverse_submissions";
    case "WINNER":
    case "CERTIFICATE":
      return "talentverse_winners";
    case "PREMIUM_MEMBERSHIP":
    case "PLATFORM_ANNOUNCEMENT":
    case "ANNOUNCEMENT":
    default:
      return "talentverse_platform";
  }
}

function isPreferenceEnabled(prefs: Record<string, unknown> | undefined, type: string): boolean {
  if (!prefs) return true;
  switch (type) {
    case "NEW_COMPETITION":
      return prefs.competitionAnnouncements !== false;
    case "REGISTRATION":
    case "SUBMISSION":
    case "SUBMISSION_REVIEW":
      return prefs.registrationAndSubmissions !== false;
    case "DEADLINE":
      return prefs.deadlineReminders !== false;
    case "WINNER":
    case "CERTIFICATE":
      return prefs.winnerAndCertificates !== false;
    case "PREMIUM_MEMBERSHIP":
      return prefs.premiumUpdates !== false;
    case "PLATFORM_ANNOUNCEMENT":
    case "ANNOUNCEMENT":
      return prefs.platformAnnouncements !== false;
    default:
      return true;
  }
}

/**
 * 1. ATOMIC COMPETITION REGISTRATION & SLOT MANAGEMENT
 * Prevents duplicate registrations and race-condition slot overbooking using a Firestore transaction.
 */
export const registerForCompetitionAtomic = onCall({ region: "us-central1" }, async (request) => {
  const caller = assertAuthenticated(request);
  const data = (request.data ?? {}) as Record<string, unknown>;

  const competitionId = typeof data.competitionId === "string" ? data.competitionId.trim() : "";
  const participantName = typeof data.participantName === "string" ? data.participantName.trim() : "";
  const emailAddress = typeof data.emailAddress === "string" ? data.emailAddress.trim() : (caller.email ?? "");
  const phoneNumber = typeof data.phoneNumber === "string" ? data.phoneNumber.trim() : "";
  const rulesAccepted = data.rulesAccepted === true;

  if (!ID_PATTERN.test(competitionId)) {
    throw new HttpsError("invalid-argument", "Invalid competition ID.");
  }
  if (participantName.length < 2 || participantName.length > 80) {
    throw new HttpsError("invalid-argument", "Participant name must be between 2 and 80 characters.");
  }
  if (!rulesAccepted) {
    throw new HttpsError("failed-precondition", "Competition rules must be accepted before registering.");
  }

  const registrationId = `${competitionId}_${caller.uid}`;
  const compRef = db.collection("competitions").doc(competitionId);
  const regRef = db.collection("registrations").doc(registrationId);

  const result = await db.runTransaction(async (tx) => {
    const [compSnap, existingRegSnap] = await Promise.all([tx.get(compRef), tx.get(regRef)]);

    if (!compSnap.exists) {
      throw new HttpsError("not-found", "Competition does not exist.");
    }
    if (existingRegSnap.exists) {
      throw new HttpsError("already-exists", "You are already registered for this competition.");
    }

    const comp = compSnap.data() ?? {};
    if (comp.published !== true || comp.status !== "REGISTRATION_OPEN") {
      throw new HttpsError("failed-precondition", "Registration is currently closed for this competition.");
    }

    const availableSlots = typeof comp.availableSlots === "number" ? comp.availableSlots : 0;
    if (availableSlots <= 0) {
      throw new HttpsError("resource-exhausted", "All free slots for this competition are full.");
    }

    const now = FieldValue.serverTimestamp();
    tx.update(compRef, {
      availableSlots: availableSlots - 1,
      updatedAt: now,
    });

    tx.set(regRef, {
      userId: caller.uid,
      competitionId,
      competitionName: String(comp.title ?? ""),
      competitionCategory: String(comp.category ?? "DRAWING"),
      competitionTopic: String(comp.topic ?? ""),
      participantName,
      emailAddress,
      phoneNumber,
      submissionDeadline: String(comp.submissionDeadline ?? ""),
      status: "CONFIRMED",
      rulesAccepted: true,
      createdAt: now,
      updatedAt: now,
    });

    const notifRef = db.collection("notifications").doc();
    tx.set(notifRef, {
      userId: caller.uid,
      type: "REGISTRATION",
      title: "Registration Confirmed",
      message: `Your free slot for ${String(comp.title ?? "TalentVerse Competition")} is confirmed. Submit before ${String(comp.submissionDeadline ?? "the deadline")}.`,
      unread: true,
      targetCompetitionId: competitionId,
      targetCategory: String(comp.category ?? "DRAWING"),
      opensWinnersGallery: false,
      opensProfileTab: 0,
      opensPremiumScreen: false,
      opensExploreScreen: false,
      deliveryChannel: "FCM_PUSH",
      createdAt: now,
      updatedAt: now,
    });

    return { registrationId, remainingSlots: availableSlots - 1 };
  });

  return result;
});

/**
 * 2. TRUSTED WINNER DECLARATION & PERFORMANCE-ONLY LEADERBOARD CALCULATION
 * Admin-verified only. Strictly excludes Premium status from score/ranking calculations.
 */
export const declareWinnerAndUpdateLeaderboard = onCall({ region: "us-central1" }, async (request) => {
  const adminUid = await requireVerifiedAdmin(request);
  const data = (request.data ?? {}) as Record<string, unknown>;

  const competitionId = typeof data.competitionId === "string" ? data.competitionId.trim() : "";
  const userId = typeof data.userId === "string" ? data.userId.trim() : "";
  const placement = typeof data.placement === "string" ? data.placement.trim() : "1st Place";
  const rank = typeof data.rank === "number" && data.rank >= 1 && data.rank <= 50 ? Math.floor(data.rank) : 1;
  const juryScore = typeof data.juryScore === "number" ? Math.max(0, Math.min(100, data.juryScore)) : 95;
  const title = typeof data.title === "string" ? data.title.trim() : "";
  const summary = typeof data.summary === "string" ? data.summary.trim() : "";
  const seasonLabel = typeof data.seasonLabel === "string" ? data.seasonLabel.trim() : "Season 2026";

  if (!ID_PATTERN.test(competitionId) || !ID_PATTERN.test(userId) || title.length < 2) {
    throw new HttpsError("invalid-argument", "Valid competitionId, userId, and winning work title are required.");
  }

  const compSnap = await db.collection("competitions").doc(competitionId).get();
  if (!compSnap.exists) {
    throw new HttpsError("not-found", "Competition not found.");
  }
  const comp = compSnap.data() ?? {};
  const userSnap = await db.collection("users").doc(userId).get();
  const userProfile = userSnap.data() ?? {};

  const winnerDocId = `win_${competitionId}_${userId}`;
  const leaderboardRef = db.collection("leaderboard").doc(userId);
  const winnerRef = db.collection("winners").doc(winnerDocId);
  const auditRef = db.collection("adminAuditLogs").doc();
  const notifRef = db.collection("notifications").doc();

  // Compute placement bonus strictly from competitive performance (never membership tier)
  const placementPoints = rank === 1 ? 100 : rank === 2 ? 75 : rank === 3 ? 50 : 25;
  const scoreIncrement = Math.round((juryScore + placementPoints) * 10) / 10;

  await db.runTransaction(async (tx) => {
    const existingLb = await tx.get(leaderboardRef);
    const prevScore = typeof existingLb.data()?.score === "number" ? existingLb.data()!.score : 0;
    const prevWins = typeof existingLb.data()?.competitionsWon === "number" ? existingLb.data()!.competitionsWon : 0;
    const now = FieldValue.serverTimestamp();

    tx.set(winnerRef, {
      competitionId,
      competitionTitle: String(comp.title ?? ""),
      userId,
      creatorName: String(userProfile.displayName ?? "TalentVerse Creator"),
      creatorHandle: String(userProfile.handle ?? "@creator"),
      city: typeof userProfile.city === "string" ? userProfile.city : null,
      title,
      category: String(comp.category ?? "DRAWING"),
      placement,
      rank,
      seasonLabel,
      summary,
      juryScore,
      membershipTier: "FREE",
      bannerPreset: String(comp.bannerPreset ?? comp.category ?? "DRAWING"),
      applauseCount: 0,
      published: true,
      declaredBy: adminUid,
      createdAt: now,
      updatedAt: now,
    }, { merge: true });

    tx.set(leaderboardRef, {
      userId,
      creatorName: String(userProfile.displayName ?? "TalentVerse Creator"),
      creatorHandle: String(userProfile.handle ?? "@creator"),
      city: typeof userProfile.city === "string" ? userProfile.city : null,
      category: String(comp.category ?? "DRAWING"),
      score: Math.round((prevScore + scoreIncrement) * 10) / 10,
      competitionsWon: prevWins + 1,
      signatureWorkTitle: title,
      membershipTier: "FREE",
      seasonLabel,
      publicVisible: true,
      updatedBy: adminUid,
      createdAt: existingLb.exists ? existingLb.data()?.createdAt ?? now : now,
      updatedAt: now,
    }, { merge: true });

    tx.set(notifRef, {
      userId,
      type: "WINNER",
      title: `Winner Announced • ${placement}`,
      message: `Congratulations! "${title}" placed ${placement} in ${String(comp.title ?? "TalentVerse")}.`,
      unread: true,
      targetCompetitionId: competitionId,
      targetCategory: String(comp.category ?? "DRAWING"),
      opensWinnersGallery: true,
      opensProfileTab: null,
      opensPremiumScreen: false,
      opensExploreScreen: false,
      deliveryChannel: "FCM_PUSH",
      createdAt: now,
      updatedAt: now,
    });

    tx.set(auditRef, {
      adminUid,
      actionType: "WINNER_DECLARED",
      targetCollection: "winners",
      targetDocumentId: winnerDocId,
      targetUserId: userId,
      summary: `Declared ${placement} for ${userId} in ${competitionId} (+${scoreIncrement} performance score).`,
      createdAt: now,
    });
  });

  return { winnerId: winnerDocId, scoreIncrement };
});

/**
 * 3. PREMIUM MEMBERSHIP ENTITLEMENT VERIFICATION (GOOGLE PLAY BILLING)
 * Strictly fails closed until Google Play Developer API service account credentials are configured.
 * Never grants simulated or unverified Premium entitlements.
 */
export const verifyPlayBillingSubscription = onCall({ region: "us-central1" }, async (request) => {
  const caller = assertAuthenticated(request);
  const data = (request.data ?? {}) as Record<string, unknown>;

  const purchaseToken = typeof data.purchaseToken === "string" ? data.purchaseToken.trim() : "";
  const productId = typeof data.productId === "string" ? data.productId.trim() : "";

  if (purchaseToken.length < 16 || productId !== "talentverse_premium_monthly") {
    throw new HttpsError("invalid-argument", "Valid Play Billing purchaseToken and productId are required.");
  }

  const packageName = process.env.GOOGLE_PLAY_PACKAGE_NAME;
  const playServiceAccount = process.env.GOOGLE_PLAY_SERVICE_ACCOUNT_JSON;

  if (!packageName || !playServiceAccount) {
    logger.warn("Play Billing verification rejected because Google Play Developer API credentials are not configured.", {
      uid: caller.uid,
      productId,
    });
    throw new HttpsError(
      "failed-precondition",
      "Google Play Developer API server credentials are not configured. Configure GOOGLE_PLAY_PACKAGE_NAME and GOOGLE_PLAY_SERVICE_ACCOUNT_JSON in Firebase Functions secrets before enabling live subscriptions."
    );
  }

  // Real Play Developer API v3 integration point (androidpublisher v3 subscriptionsv2.get)
  // Intentionally fails closed rather than writing an unverified ACTIVE entitlement.
  throw new HttpsError(
    "unimplemented",
    "Connect the configured Google Play Developer API client to verify subscriptionState === SUBSCRIPTION_STATE_ACTIVE before writing /memberships/{uid}."
  );
});

/**
 * 4. SCHEDULED DEADLINE REMINDERS
 * Scans upcoming deadlines within 48h and sends idempotent reminders to registered creators who haven't submitted.
 */
export const sendDeadlineReminders = onSchedule(
  { schedule: "every 6 hours", region: "us-central1" },
  async () => {
    const nowMillis = Date.now();
    const horizonMillis = nowMillis + 48 * 60 * 60 * 1000;

    const compsSnap = await db
      .collection("competitions")
      .where("published", "==", true)
      .where("status", "in", ["REGISTRATION_OPEN", "SUBMISSION_OPEN"])
      .get();

    let remindersSent = 0;

    for (const compDoc of compsSnap.docs) {
      const comp = compDoc.data();
      const deadlineTs = comp.submissionDeadlineAt instanceof Timestamp ? comp.submissionDeadlineAt : null;
      if (!deadlineTs) continue;

      const deadlineMillis = deadlineTs.toMillis();
      if (deadlineMillis <= nowMillis || deadlineMillis > horizonMillis) continue;

      const regsSnap = await db
        .collection("registrations")
        .where("competitionId", "==", compDoc.id)
        .where("status", "==", "CONFIRMED")
        .get();

      for (const regDoc of regsSnap.docs) {
        const reg = regDoc.data();
        const uid = String(reg.userId ?? "");
        if (!uid) continue;

        const submissionSnap = await db.collection("submissions").doc(`${compDoc.id}_${uid}`).get();
        if (submissionSnap.exists) continue; // Already submitted

        const userSnap = await db.collection("users").doc(uid).get();
        const prefs = userSnap.data()?.notificationPreferences as Record<string, unknown> | undefined;
        if (!isPreferenceEnabled(prefs, "DEADLINE")) continue;

        const reminderDocId = `deadline_${compDoc.id}_${uid}`;
        const notifRef = db.collection("notifications").doc(reminderDocId);
        const existingNotif = await notifRef.get();
        if (existingNotif.exists) continue; // Idempotent: send once per competition

        const now = FieldValue.serverTimestamp();
        await notifRef.set({
          userId: uid,
          type: "DEADLINE",
          title: "Submission Deadline Approaching",
          message: `Less than 48 hours left to upload your entry for ${String(comp.title ?? "your registered competition")}.`,
          unread: true,
          targetCompetitionId: compDoc.id,
          targetCategory: String(comp.category ?? "DRAWING"),
          opensWinnersGallery: false,
          opensProfileTab: null,
          opensPremiumScreen: false,
          opensExploreScreen: false,
          deliveryChannel: "FCM_PUSH",
          createdAt: now,
          updatedAt: now,
        });
        remindersSent += 1;
      }
    }

    logger.info("Scheduled deadline reminder sweep completed", { remindersSent });
  }
);

/**
 * 5. REAL FCM PUSH DELIVERY + INVALID TOKEN CLEANUP
 * Triggered whenever a document is created in `/notifications/{notificationId}`.
 */
export const deliverPushOnNotificationCreated = onDocumentCreated(
  {
    document: "notifications/{notificationId}",
    database: DATABASE_ID,
    region: "us-central1",
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const notif = snap.data();
    const userId = typeof notif.userId === "string" ? notif.userId : "";
    const title = typeof notif.title === "string" ? notif.title : "TalentVerse";
    const body = typeof notif.message === "string" ? notif.message : "";
    const type = typeof notif.type === "string" ? notif.type : "ANNOUNCEMENT";

    if (!userId || !body) return;

    // Respect the recipient's saved notification preferences
    const userSnap = await db.collection("users").doc(userId).get();
    const prefs = userSnap.data()?.notificationPreferences as Record<string, unknown> | undefined;
    if (!isPreferenceEnabled(prefs, type)) {
      logger.info("Skipping FCM push due to user notification preferences", { userId, type });
      return;
    }

    const tokensSnap = await db
      .collection("users")
      .doc(userId)
      .collection("fcmTokens")
      .where("active", "==", true)
      .get();

    if (tokensSnap.empty) {
      return;
    }

    const tokenDocs = tokensSnap.docs
      .map((doc) => ({ id: doc.id, token: String(doc.data().token ?? "") }))
      .filter((entry) => entry.token.length >= 20);

    if (tokenDocs.length === 0) return;

    const channelId = channelIdForNotificationType(type);
    const dataPayload: Record<string, string> = {
      notificationId: snap.id,
      type,
      title,
      message: body,
      opensWinnersGallery: String(notif.opensWinnersGallery === true),
      opensPremiumScreen: String(notif.opensPremiumScreen === true),
      opensExploreScreen: String(notif.opensExploreScreen === true),
    };
    if (typeof notif.targetCompetitionId === "string" && notif.targetCompetitionId.length > 0) {
      dataPayload.targetCompetitionId = notif.targetCompetitionId;
    }
    if (typeof notif.targetCategory === "string" && notif.targetCategory.length > 0) {
      dataPayload.targetCategory = notif.targetCategory;
    }
    if (typeof notif.opensProfileTab === "number") {
      dataPayload.opensProfileTab = String(notif.opensProfileTab);
    }

    const response = await messaging.sendEachForMulticast({
      tokens: tokenDocs.map((t) => t.token),
      notification: { title, body },
      data: dataPayload,
      android: {
        priority: "high",
        notification: {
          channelId,
        },
      },
    });

    // Clean up invalid or unregistered device tokens automatically
    const staleDeletes: Promise<unknown>[] = [];
    response.responses.forEach((res, idx) => {
      if (!res.success && res.error) {
        const code = res.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-registration-token"
        ) {
          const staleDocId = tokenDocs[idx].id;
          staleDeletes.push(
            db.collection("users").doc(userId).collection("fcmTokens").doc(staleDocId).delete()
          );
        }
      }
    });

    if (staleDeletes.length > 0) {
      await Promise.allSettled(staleDeletes);
      logger.info("Pruned stale FCM tokens", { userId, prunedCount: staleDeletes.length });
    }
  }
);
