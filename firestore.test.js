const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";

const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const ADMIN_UID = "admin_uid_001";
const OWNER_EMAIL = "harshmahato150@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validProfilePayload(uid, overrides = {}) {
  const ts = pastDate();
  return {
    userId: uid,
    displayName: "Aarav Sen",
    handle: "@aarav_creates",
    email: "aarav@example.com",
    photoUrl: "https://lh3.googleusercontent.com/a/example",
    bio: "Exploring visual storytelling and acoustic vocal arrangements.",
    city: "Bengaluru, IN",
    primaryDiscipline: "DRAWING",
    profileBannerTagline: "Creating across canvas and sound",
    creativeInterests: ["Digital Illustration", "Acoustic Vocals"],
    authProvider: "google.com",
    createdAt: ts,
    updatedAt: ts,
    lastLoginAt: ts,
    ...overrides,
  };
}

function validCompetitionPayload(adminUid, overrides = {}) {
  const ts = pastDate();
  return {
    title: "Monsoon Watercolor Challenge",
    subtitle: "Capture the warmth of monsoon reflections.",
    category: "DRAWING",
    description:
      "Create an original illustration inspired by monsoon skies, reflections, and urban calm.",
    topic: "Rainlit Reflections",
    totalSlots: 100,
    availableSlots: 42,
    registrationDeadline: "Oct 30, 2026",
    submissionDeadline: "Nov 10, 2026",
    rules: ["Original artwork only", "No AI-generated submissions"],
    eligibility: ["Open to all registered creators"],
    recognitionHighlight: "Official Certificate & Hall of Fame Spotlight",
    recognitionHighlights: ["Verified Digital Certificate", "Winners Gallery Feature"],
    status: "REGISTRATION_OPEN",
    bannerPreset: "DRAWING",
    featured: true,
    published: true,
    hostName: "TalentVerse Curators",
    tags: ["drawing", "monsoon", "watercolor"],
    createdBy: adminUid,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validRegistrationPayload(competitionId, uid, overrides = {}) {
  const ts = pastDate();
  return {
    userId: uid,
    competitionId,
    competitionName: "Monsoon Watercolor Challenge",
    competitionCategory: "DRAWING",
    competitionTopic: "Rainlit Reflections",
    participantName: "Aarav Sen",
    emailAddress: "aarav@example.com",
    phoneNumber: "+919876543210",
    submissionDeadline: "Nov 10, 2026",
    status: "CONFIRMED",
    rulesAccepted: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validSubmissionPayload(competitionId, uid, overrides = {}) {
  const ts = pastDate();
  const detId = `${competitionId}_${uid}`;
  return {
    userId: uid,
    competitionId,
    registrationId: detId,
    competitionTitle: "Monsoon Watercolor Challenge",
    competitionTopic: "Rainlit Reflections",
    category: "DRAWING",
    entryTitle: "Lanterns After Rain",
    creatorNotes: "Painted using digital gouache brushes.",
    attachmentName: "lanterns_after_rain.png",
    mediaUrl: "https://storage.googleapis.com/talentverse-demo/lanterns.png",
    mimeType: "image/png",
    fileSizeBytes: 1048576,
    status: "PENDING_REVIEW",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validWinnerPayload(competitionId, winnerUid, adminUid, overrides = {}) {
  const ts = pastDate();
  return {
    competitionId,
    submissionId: `${competitionId}_${winnerUid}`,
    userId: winnerUid,
    creatorName: "Aarav Sen",
    creatorHandle: "@aarav_creates",
    title: "Lanterns After Rain",
    category: "DRAWING",
    placement: "1st Place",
    seasonLabel: "Season 5",
    summary: "Remarkable color balance and atmospheric light.",
    bannerPreset: "DRAWING",
    applauseCount: 120,
    published: true,
    declaredBy: adminUid,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validLeaderboardPayload(uid, adminUid, overrides = {}) {
  const ts = pastDate();
  return {
    userId: uid,
    creatorName: "Aarav Sen",
    creatorHandle: "@aarav_creates",
    category: "DRAWING",
    score: 940,
    competitionsWon: 3,
    seasonLabel: "Season 5",
    publicVisible: true,
    updatedBy: adminUid,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validNotificationPayload(uid, overrides = {}) {
  const ts = pastDate();
  return {
    userId: uid,
    type: "WINNER",
    title: "Winner Announced!",
    message: "Congratulations! Check out the Season 5 Winners Gallery.",
    unread: true,
    targetCompetitionId: "comp_1",
    targetCategory: "DRAWING",
    opensWinnersGallery: true,
    opensPremiumScreen: false,
    opensExploreScreen: false,
    deliveryChannel: "FIRESTORE_IN_APP",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validArtworkPayload(uid, overrides = {}) {
  const ts = pastDate();
  return {
    userId: uid,
    submissionId: `comp_1_${uid}`,
    artistName: "Aarav Sen",
    artistHandle: "@aarav_creates",
    title: "Lanterns After Rain",
    category: "DRAWING",
    bannerPreset: "DRAWING",
    imageUrl: "https://storage.googleapis.com/talentverse-demo/lanterns.png",
    likeCount: 0,
    featured: false,
    trending: false,
    published: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validMembershipPayload(uid, overrides = {}) {
  const ts = pastDate();
  return {
    userId: uid,
    tier: "PREMIUM",
    status: "ACTIVE",
    planId: "talentverse_premium_monthly",
    billingProvider: "GOOGLE_PLAY_BILLING",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

async function seedAdminMarker(uid = ADMIN_UID) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(uid).set({
      grantedAt: pastDate(),
    });
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// =============================================================================
// 0. Global Unauthenticated Denial Across All Collections
// =============================================================================
test("Unauthenticated users are denied read and write access across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("competitions").where("published", "==", true).get());
  await assertFails(unauthDb.collection("registrations").doc(`comp_1_${ALICE_UID}`).get());
  await assertFails(unauthDb.collection("submissions").doc(`comp_1_${ALICE_UID}`).get());
  await assertFails(unauthDb.collection("winners").where("published", "==", true).get());
  await assertFails(unauthDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(unauthDb.collection("notifications").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("artworks").where("published", "==", true).get());
  await assertFails(unauthDb.collection("memberships").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("admins").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("competitions").doc("comp_1").set(validCompetitionPayload(ADMIN_UID))
  );
});

// =============================================================================
// 1. /users & /admins (Profile Ownership, PII Protection, Admin Verification)
// =============================================================================
test("Users: owner CRUD works; cross-user PII access, collection list, ghost fields, and admin self-promotion fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(aliceRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(aliceRef.get());

  // Login sync update
  await assertSucceeds(
    aliceRef.update({
      displayName: "Aarav S.",
      email: "aarav.new@example.com",
      photoUrl: "https://lh3.googleusercontent.com/a/updated",
      updatedAt: pastDate(1000),
      lastLoginAt: pastDate(1000),
    })
  );

  // Permitted Creator Studio profile edit
  await assertSucceeds(
    aliceRef.update({
      displayName: "Aarav Studio",
      handle: "@aarav.studio",
      bio: "Updated bio",
      city: "Mumbai, IN",
      primaryDiscipline: "SINGING",
      profileBannerTagline: "Canvas & Voice",
      creativeInterests: ["Acoustic Vocals"],
      updatedAt: pastDate(500),
    })
  );

  // Cannot inject admin or premium fields or @DocumentId 'id'
  await assertFails(aliceRef.update({ isAdmin: true, updatedAt: pastDate(200) }));
  await assertFails(aliceRef.update({ role: "admin", updatedAt: pastDate(200) }));
  await assertFails(aliceRef.update({ membershipTier: "PREMIUM", updatedAt: pastDate(200) }));
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, { id: ALICE_UID }))
  );

  // Cannot mutate immutable createdAt or userId
  await assertFails(aliceRef.update({ createdAt: pastDate(100), updatedAt: pastDate(100) }));
  await assertFails(aliceRef.update({ userId: BOB_UID, updatedAt: pastDate(100) }));

  // Bob cannot read, update, delete Alice's profile or list /users
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked", updatedAt: pastDate(100) })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());

  // Self-check /admins allowed for own UID; writing to /admins always denied
  await assertSucceeds(aliceDb.collection("admins").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("admins").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ grantedAt: pastDate() }));

  await assertSucceeds(aliceRef.delete());
});

test("Admin email spoofing (email_verified: false) is strictly denied, while verified owner & /admins/{uid} succeed", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: OWNER_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofedAdminDb.collection("competitions").doc("comp_spoof").set(validCompetitionPayload("spoof_uid"))
  );

  const verifiedOwnerDb = testEnv
    .authenticatedContext("owner_uid", {
      email: OWNER_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    verifiedOwnerDb.collection("competitions").doc("comp_owner").set(validCompetitionPayload("owner_uid"))
  );
});

// =============================================================================
// 2. /competitions (Admin-Only Writes, Published-Only User Reads)
// =============================================================================
test("Competitions: only verified admins can create/edit/delete; users read published only", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Regular user cannot create competition
  await assertFails(
    aliceDb.collection("competitions").doc("comp_user").set(validCompetitionPayload(ALICE_UID))
  );

  // Verified admin creates a published competition and a draft competition
  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_pub").set(validCompetitionPayload(ADMIN_UID, { published: true }))
  );
  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_draft").set(validCompetitionPayload(ADMIN_UID, { published: false }))
  );

  // Regular user can read published competition and run filtered query, but CANNOT read draft or unfiltered list
  await assertSucceeds(aliceDb.collection("competitions").doc("comp_pub").get());
  await assertSucceeds(aliceDb.collection("competitions").where("published", "==", true).get());
  await assertFails(aliceDb.collection("competitions").doc("comp_draft").get());
  await assertFails(aliceDb.collection("competitions").get());

  // Regular user cannot update or delete competition
  await assertFails(
    aliceDb.collection("competitions").doc("comp_pub").update({
      title: "Hacked Title",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(aliceDb.collection("competitions").doc("comp_pub").delete());

  // Admin can update and delete competition
  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_pub").update({
      status: "SUBMISSION_OPEN",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(adminDb.collection("competitions").doc("comp_draft").delete());
});

// =============================================================================
// 3. /registrations (Self-Only, Deterministic ID, Parent Competition Gate)
// =============================================================================
test("Registrations: users register only for themselves on open published competitions", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_open").set(validCompetitionPayload(ADMIN_UID))
  );
  await assertSucceeds(
    adminDb
      .collection("competitions")
      .doc("comp_closed")
      .set(validCompetitionPayload(ADMIN_UID, { status: "REGISTRATION_CLOSED" }))
  );
  await assertSucceeds(
    adminDb
      .collection("competitions")
      .doc("comp_full")
      .set(validCompetitionPayload(ADMIN_UID, { availableSlots: 0 }))
  );

  const validRegId = `comp_open_${ALICE_UID}`;

  // Alice can register herself for open published competition
  await assertSucceeds(
    aliceDb.collection("registrations").doc(validRegId).set(validRegistrationPayload("comp_open", ALICE_UID))
  );

  // Alice can read & query her own registrations, but cannot run unfiltered list
  await assertSucceeds(aliceDb.collection("registrations").doc(validRegId).get());
  await assertSucceeds(aliceDb.collection("registrations").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("registrations").get());

  // Bob cannot read Alice's registration (contains PII email/phone) or register on Alice's behalf
  await assertFails(bobDb.collection("registrations").doc(validRegId).get());
  await assertFails(
    bobDb
      .collection("registrations")
      .doc(`comp_open_${ALICE_UID}_spoof`)
      .set(validRegistrationPayload("comp_open", ALICE_UID))
  );

  // Non-deterministic doc ID rejected
  await assertFails(
    bobDb.collection("registrations").doc("random_reg_id").set(validRegistrationPayload("comp_open", BOB_UID))
  );

  // Must accept rules
  await assertFails(
    bobDb
      .collection("registrations")
      .doc(`comp_open_${BOB_UID}`)
      .set(validRegistrationPayload("comp_open", BOB_UID, { rulesAccepted: false }))
  );

  // Closed or full competitions rejected
  await assertFails(
    bobDb
      .collection("registrations")
      .doc(`comp_closed_${BOB_UID}`)
      .set(validRegistrationPayload("comp_closed", BOB_UID))
  );
  await assertFails(
    bobDb
      .collection("registrations")
      .doc(`comp_full_${BOB_UID}`)
      .set(validRegistrationPayload("comp_full", BOB_UID))
  );
});

// =============================================================================
// 4. /submissions (Own Registration Required, No Self-Approval, Admin Review)
// =============================================================================
test("Submissions: users submit PENDING_REVIEW for own registration; cannot self-approve; admins approve/reject", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_1").set(validCompetitionPayload(ADMIN_UID))
  );
  await assertSucceeds(
    aliceDb
      .collection("registrations")
      .doc(`comp_1_${ALICE_UID}`)
      .set(validRegistrationPayload("comp_1", ALICE_UID))
  );

  const aliceSubId = `comp_1_${ALICE_UID}`;

  // Bob has NO registration -> cannot submit
  await assertFails(
    bobDb
      .collection("submissions")
      .doc(`comp_1_${BOB_UID}`)
      .set(validSubmissionPayload("comp_1", BOB_UID))
  );

  // Alice cannot submit directly as APPROVED
  await assertFails(
    aliceDb
      .collection("submissions")
      .doc(aliceSubId)
      .set(validSubmissionPayload("comp_1", ALICE_UID, { status: "APPROVED" }))
  );

  // Alice submits PENDING_REVIEW linked to her confirmed registration -> succeeds
  await assertSucceeds(
    aliceDb.collection("submissions").doc(aliceSubId).set(validSubmissionPayload("comp_1", ALICE_UID))
  );

  // Alice can edit entryTitle while PENDING_REVIEW
  await assertSucceeds(
    aliceDb.collection("submissions").doc(aliceSubId).update({
      entryTitle: "Lanterns After Rain (Final)",
      updatedAt: pastDate(1000),
    })
  );

  // Alice CANNOT approve her own submission
  await assertFails(
    aliceDb.collection("submissions").doc(aliceSubId).update({
      status: "APPROVED",
      reviewedBy: ALICE_UID,
      reviewedAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot read Alice's submission
  await assertFails(bobDb.collection("submissions").doc(aliceSubId).get());

  // Verified admin approves Alice's submission -> succeeds
  await assertSucceeds(
    adminDb.collection("submissions").doc(aliceSubId).update({
      status: "APPROVED",
      reviewedBy: ADMIN_UID,
      reviewedAt: pastDate(400),
      updatedAt: pastDate(400),
    })
  );

  // Once APPROVED, Alice cannot mutate or delete her submission
  await assertFails(
    aliceDb.collection("submissions").doc(aliceSubId).update({
      entryTitle: "Post-approval tamper",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(aliceDb.collection("submissions").doc(aliceSubId).delete());
});

// =============================================================================
// 5. /winners (Admin-Only Declaration; Published Public Reads)
// =============================================================================
test("Winners: only verified admins can declare/edit/delete winners; users read published only", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_1").set(validCompetitionPayload(ADMIN_UID))
  );

  // Non-admin cannot declare themselves winner
  await assertFails(
    aliceDb
      .collection("winners")
      .doc("win_1")
      .set(validWinnerPayload("comp_1", ALICE_UID, ALICE_UID))
  );

  // Admin declares published winner & unpublished draft winner
  await assertSucceeds(
    adminDb
      .collection("winners")
      .doc("win_1")
      .set(validWinnerPayload("comp_1", ALICE_UID, ADMIN_UID, { published: true }))
  );
  await assertSucceeds(
    adminDb
      .collection("winners")
      .doc("win_draft")
      .set(validWinnerPayload("comp_1", BOB_UID, ADMIN_UID, { published: false }))
  );

  // Signed-in user can read published winners via filtered query, not drafts or unfiltered list
  await assertSucceeds(aliceDb.collection("winners").where("published", "==", true).get());
  await assertFails(aliceDb.collection("winners").doc("win_draft").get());
  await assertFails(aliceDb.collection("winners").get());

  // Non-admin cannot edit or delete winner
  await assertFails(
    aliceDb.collection("winners").doc("win_1").update({ placement: "Grand Champion", updatedAt: pastDate(100) })
  );
  await assertFails(aliceDb.collection("winners").doc("win_1").delete());
});

// =============================================================================
// 6. /leaderboard (Tamper-Proof Performance Scores)
// =============================================================================
test("Leaderboard: users cannot create, modify, or manipulate scores; only admins write", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Regular user cannot create or boost own leaderboard entry
  await assertFails(
    aliceDb
      .collection("leaderboard")
      .doc(`season5_${ALICE_UID}`)
      .set(validLeaderboardPayload(ALICE_UID, ALICE_UID, { score: 999999 }))
  );

  // Admin writes verified performance score
  await assertSucceeds(
    adminDb
      .collection("leaderboard")
      .doc(`season5_${ALICE_UID}`)
      .set(validLeaderboardPayload(ALICE_UID, ADMIN_UID))
  );

  // Regular user can read public leaderboard (filtered)
  await assertSucceeds(aliceDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(aliceDb.collection("leaderboard").get());

  // Regular user cannot tamper with score or delete entry
  await assertFails(
    aliceDb.collection("leaderboard").doc(`season5_${ALICE_UID}`).update({
      score: 99999,
      updatedAt: pastDate(200),
    })
  );
  await assertFails(aliceDb.collection("leaderboard").doc(`season5_${ALICE_UID}`).delete());

  // Admin updates score cleanly
  await assertSucceeds(
    adminDb.collection("leaderboard").doc(`season5_${ALICE_UID}`).update({
      score: 980,
      updatedBy: ADMIN_UID,
      updatedAt: pastDate(100),
    })
  );
});

// =============================================================================
// 7. /notifications (Recipient Ownership, Mark-Read Only, No Forgery)
// =============================================================================
test("Notifications: strict recipient ownership; users can mark read & delete own, cannot forge or access others", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Regular user cannot forge a winner/admin notification
  await assertFails(
    aliceDb.collection("notifications").doc("notif_forged").set(validNotificationPayload(ALICE_UID))
  );

  // Admin dispatches notification to Alice
  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_1").set(validNotificationPayload(ALICE_UID))
  );

  // Alice can read & list her own notifications (filtered)
  await assertSucceeds(aliceDb.collection("notifications").doc("notif_1").get());
  await assertSucceeds(aliceDb.collection("notifications").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("notifications").get());

  // Alice can mark her own notification read
  await assertSucceeds(
    aliceDb.collection("notifications").doc("notif_1").update({
      unread: false,
      updatedAt: pastDate(500),
    })
  );

  // Alice CANNOT edit title/message of notification
  await assertFails(
    aliceDb.collection("notifications").doc("notif_1").update({
      title: "Tampered Announcement",
      updatedAt: pastDate(200),
    })
  );

  // Bob CANNOT read, update, or delete Alice's notification
  await assertFails(bobDb.collection("notifications").doc("notif_1").get());
  await assertFails(
    bobDb.collection("notifications").doc("notif_1").update({ unread: false, updatedAt: pastDate(100) })
  );
  await assertFails(bobDb.collection("notifications").doc("notif_1").delete());

  // Alice can delete her own notification
  await assertSucceeds(aliceDb.collection("notifications").doc("notif_1").delete());
});

// =============================================================================
// 8. /artworks & /artworks/{id}/likes/{uid} (Atomic Single-Like & Admin Curation)
// =============================================================================
test("Artworks & Likes: atomic single-like batch succeeds once; duplicate likes, standalone inflation, and feature tampering fail", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Admin publishes artwork
  await assertSucceeds(
    adminDb.collection("artworks").doc("art_1").set(validArtworkPayload(ALICE_UID))
  );

  const bobArtRef = bobDb.collection("artworks").doc("art_1");
  const bobLikeRef = bobArtRef.collection("likes").doc(BOB_UID);

  // Bob CANNOT inflate likeCount without creating /likes/{BOB_UID} receipt
  await assertFails(bobArtRef.update({ likeCount: 1, updatedAt: pastDate(500) }));
  await assertFails(bobArtRef.update({ likeCount: 50, updatedAt: pastDate(500) }));

  // Bob CANNOT toggle featured or trending
  await assertFails(bobArtRef.update({ featured: true, updatedAt: pastDate(500) }));

  // Bob CANNOT create standalone like receipt without incrementing artwork likeCount
  await assertFails(
    bobLikeRef.set({ userId: BOB_UID, artworkId: "art_1", createdAt: pastDate(500) })
  );

  // Atomic batch: Bob increments likeCount by +1 AND writes his /likes/{BOB_UID} receipt -> succeeds
  const validBatch = bobDb.batch();
  validBatch.update(bobArtRef, { likeCount: 1, updatedAt: pastDate(400) });
  validBatch.set(bobLikeRef, { userId: BOB_UID, artworkId: "art_1", createdAt: pastDate(400) });
  await assertSucceeds(validBatch.commit());

  // Second like attempt by Bob -> FAILS (prevents liking same artwork multiple times)
  const duplicateBatch = bobDb.batch();
  duplicateBatch.update(bobArtRef, { likeCount: 2, updatedAt: pastDate(200) });
  duplicateBatch.set(bobLikeRef, { userId: BOB_UID, artworkId: "art_1", createdAt: pastDate(200) });
  await assertFails(duplicateBatch.commit());

  // Verified admin can feature & mark trending
  await assertSucceeds(
    adminDb.collection("artworks").doc("art_1").update({
      featured: true,
      trending: true,
      updatedAt: pastDate(100),
    })
  );

  // Regular user can list published artworks (filtered), not unfiltered
  await assertSucceeds(bobDb.collection("artworks").where("published", "==", true).get());
  await assertFails(bobDb.collection("artworks").get());
});

// =============================================================================
// 9. /memberships (Strictly Server-Verified; Zero Client Writes Allowed)
// =============================================================================
test("Memberships: users read only own membership; neither users nor client admins can self-grant Premium", async () => {
  await seedAdminMarker(ADMIN_UID);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("memberships").doc(ALICE_UID).set(validMembershipPayload(ALICE_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Owner and admin can read Alice's membership
  await assertSucceeds(aliceDb.collection("memberships").doc(ALICE_UID).get());
  await assertSucceeds(adminDb.collection("memberships").doc(ALICE_UID).get());

  // Bob cannot read Alice's membership or list memberships
  await assertFails(bobDb.collection("memberships").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("memberships").get());

  // Alice CANNOT grant herself Premium or modify membership
  await assertFails(
    aliceDb.collection("memberships").doc(ALICE_UID).set(validMembershipPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("memberships").doc(ALICE_UID).update({
      tier: "PREMIUM",
      status: "ACTIVE",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(aliceDb.collection("memberships").doc(ALICE_UID).delete());

  // Even client admin SDK is blocked from writing /memberships (strictly backend Admin SDK only)
  await assertFails(
    adminDb.collection("memberships").doc(BOB_UID).set(validMembershipPayload(BOB_UID))
  );
});

// =============================================================================
// 10. Phase 4: Notification Preferences & Competition Slot Protection
// =============================================================================
test("Phase 4: users can update validated notificationPreferences; invalid maps and client slot tampering are rejected", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(aliceRef.set(validProfilePayload(ALICE_UID)));

  // Valid notificationPreferences update succeeds
  await assertSucceeds(
    aliceRef.update({
      notificationPreferences: {
        competitionAnnouncements: true,
        registrationAndSubmissions: true,
        deadlineReminders: false,
        winnerAndCertificates: true,
        premiumUpdates: false,
        platformAnnouncements: true,
      },
      updatedAt: pastDate(500),
    })
  );

  // Invalid notificationPreferences (extra ghost field or non-boolean) fails
  await assertFails(
    aliceRef.update({
      notificationPreferences: {
        competitionAnnouncements: true,
        registrationAndSubmissions: true,
        deadlineReminders: false,
        winnerAndCertificates: true,
        premiumUpdates: false,
        platformAnnouncements: true,
        isAdmin: true,
      },
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceRef.update({
      notificationPreferences: {
        competitionAnnouncements: "yes",
        registrationAndSubmissions: true,
        deadlineReminders: false,
        winnerAndCertificates: true,
        premiumUpdates: false,
        platformAnnouncements: true,
      },
      updatedAt: pastDate(400),
    })
  );

  // Seed published open competition; non-admin registers once
  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_slots").set(validCompetitionPayload(ADMIN_UID))
  );
  const regRef = aliceDb.collection("registrations").doc(`comp_slots_${ALICE_UID}`);
  await assertSucceeds(regRef.set(validRegistrationPayload("comp_slots", ALICE_UID)));

  // Duplicate overwrite of deterministic registration by regular user fails (update is admin-only)
  await assertFails(
    regRef.set(validRegistrationPayload("comp_slots", ALICE_UID, { participantName: "Duplicate" }))
  );

  // Regular user CANNOT decrement or mutate protected competition availableSlots directly
  await assertFails(
    aliceDb.collection("competitions").doc("comp_slots").update({
      availableSlots: 41,
      updatedAt: pastDate(200),
    })
  );
});

// =============================================================================
// 11. Phase 5: Category-Aware Submission Validation (Storage Path, MIME & Size)
// =============================================================================
function validCertificatePayload(userId, competitionId, adminUid, overrides = {}) {
  const ts = pastDate();
  const certId = `cert_${competitionId}_${userId}`;
  return {
    userId,
    competitionId,
    submissionId: `${competitionId}_${userId}`,
    recipientName: "Aarav Sen",
    title: "Certificate of Verified Participation",
    competitionTitle: "Monsoon Watercolor Challenge",
    category: "DRAWING",
    badgeLabel: "Approved Entry",
    verificationCode: "TV-CERT-2026-ABCD1234",
    certificateRef: `certificates/${userId}/${certId}/certificate.pdf`,
    issuedBy: adminUid,
    revoked: false,
    issuedAt: ts,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validAuditLogPayload(adminUid, overrides = {}) {
  const ts = pastDate();
  return {
    adminUid,
    actionType: "SUBMISSION_APPROVED",
    targetCollection: "submissions",
    targetDocumentId: `comp_1_${ALICE_UID}`,
    targetUserId: ALICE_UID,
    summary: "Approved Alice's watercolor submission",
    createdAt: ts,
    ...overrides,
  };
}

test("Phase 5 Submissions: enforces Drawing/Audio MIME & size limits, strict storagePath ownership, and admin review feedback", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Seed Drawing, Singing, Storytelling, and Voiceover competitions
  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_draw").set(validCompetitionPayload(ADMIN_UID, { category: "DRAWING" }))
  );
  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_sing").set(validCompetitionPayload(ADMIN_UID, { category: "SINGING" }))
  );
  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_story").set(validCompetitionPayload(ADMIN_UID, { category: "STORYTELLING" }))
  );
  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_vo").set(validCompetitionPayload(ADMIN_UID, { category: "VOICEOVER" }))
  );

  // Register Alice for all four competitions
  for (const [compId, cat] of [
    ["comp_draw", "DRAWING"],
    ["comp_sing", "SINGING"],
    ["comp_story", "STORYTELLING"],
    ["comp_vo", "VOICEOVER"],
  ]) {
    await assertSucceeds(
      aliceDb
        .collection("registrations")
        .doc(`${compId}_${ALICE_UID}`)
        .set(validRegistrationPayload(compId, ALICE_UID, { competitionCategory: cat }))
    );
  }

  // Drawing: audio MIME rejected; > 15 MB rejected; spoofed storagePath rejected
  const drawSubId = `comp_draw_${ALICE_UID}`;
  await assertFails(
    aliceDb.collection("submissions").doc(drawSubId).set(
      validSubmissionPayload("comp_draw", ALICE_UID, {
        category: "DRAWING",
        mimeType: "audio/mpeg",
        storagePath: `submissions/${ALICE_UID}/comp_draw/${drawSubId}/wrong.mp3`,
      })
    )
  );
  await assertFails(
    aliceDb.collection("submissions").doc(drawSubId).set(
      validSubmissionPayload("comp_draw", ALICE_UID, {
        category: "DRAWING",
        mimeType: "image/jpeg",
        fileSizeBytes: 15728641, // 15 MB + 1 byte
        storagePath: `submissions/${ALICE_UID}/comp_draw/${drawSubId}/too_big.jpg`,
      })
    )
  );
  await assertFails(
    aliceDb.collection("submissions").doc(drawSubId).set(
      validSubmissionPayload("comp_draw", ALICE_UID, {
        category: "DRAWING",
        mimeType: "image/jpg",
        storagePath: `submissions/${BOB_UID}/comp_draw/${drawSubId}/spoofed.jpg`,
      })
    )
  );

  // Drawing: valid JPG <= 15 MB with scoped storagePath succeeds
  await assertSucceeds(
    aliceDb.collection("submissions").doc(drawSubId).set(
      validSubmissionPayload("comp_draw", ALICE_UID, {
        category: "DRAWING",
        mimeType: "image/jpg",
        fileSizeBytes: 15728640,
        attachmentName: "monsoon_sketch.jpg",
        storagePath: `submissions/${ALICE_UID}/comp_draw/${drawSubId}/monsoon_sketch.jpg`,
      })
    )
  );

  // Voiceover: image MIME rejected; video/mp4 rejected; > 25 MB rejected
  const voSubId = `comp_vo_${ALICE_UID}`;
  await assertFails(
    aliceDb.collection("submissions").doc(voSubId).set(
      validSubmissionPayload("comp_vo", ALICE_UID, {
        category: "VOICEOVER",
        mimeType: "image/png",
        storagePath: `submissions/${ALICE_UID}/comp_vo/${voSubId}/wrong.png`,
      })
    )
  );
  await assertFails(
    aliceDb.collection("submissions").doc(voSubId).set(
      validSubmissionPayload("comp_vo", ALICE_UID, {
        category: "VOICEOVER",
        mimeType: "video/mp4",
        storagePath: `submissions/${ALICE_UID}/comp_vo/${voSubId}/video.mp4`,
      })
    )
  );
  await assertFails(
    aliceDb.collection("submissions").doc(voSubId).set(
      validSubmissionPayload("comp_vo", ALICE_UID, {
        category: "VOICEOVER",
        mimeType: "audio/wav",
        fileSizeBytes: 26214401, // 25 MB + 1 byte
        storagePath: `submissions/${ALICE_UID}/comp_vo/${voSubId}/huge.wav`,
      })
    )
  );

  // Singing (audio/mpeg), Storytelling (audio/wav), Voiceover (audio/vnd.wave) all succeed
  await assertSucceeds(
    aliceDb.collection("submissions").doc(`comp_sing_${ALICE_UID}`).set(
      validSubmissionPayload("comp_sing", ALICE_UID, {
        category: "SINGING",
        mimeType: "audio/mpeg",
        fileSizeBytes: 8400000,
        durationMillis: 145000,
        attachmentName: "vocal_take.mp3",
        storagePath: `submissions/${ALICE_UID}/comp_sing/comp_sing_${ALICE_UID}/vocal_take.mp3`,
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("submissions").doc(`comp_story_${ALICE_UID}`).set(
      validSubmissionPayload("comp_story", ALICE_UID, {
        category: "STORYTELLING",
        mimeType: "audio/wav",
        fileSizeBytes: 12000000,
        durationMillis: 210000,
        attachmentName: "story_audio.wav",
        storagePath: `submissions/${ALICE_UID}/comp_story/comp_story_${ALICE_UID}/story_audio.wav`,
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("submissions").doc(voSubId).set(
      validSubmissionPayload("comp_vo", ALICE_UID, {
        category: "VOICEOVER",
        mimeType: "audio/vnd.wave",
        fileSizeBytes: 5200000,
        durationMillis: 72000,
        attachmentName: "character_reel.wav",
        storagePath: `submissions/${ALICE_UID}/comp_vo/${voSubId}/character_reel.wav`,
      })
    )
  );

  // Admin can reject with reviewFeedback + rejectionReason, reset to PENDING_REVIEW, and approve
  await assertSucceeds(
    adminDb.collection("submissions").doc(drawSubId).update({
      status: "REJECTED",
      rejectionReason: "Audio/image framing needs higher contrast.",
      reviewFeedback: "Audio/image framing needs higher contrast.",
      reviewedBy: ADMIN_UID,
      reviewedAt: pastDate(600),
      updatedAt: pastDate(600),
    })
  );
  await assertSucceeds(
    adminDb.collection("submissions").doc(drawSubId).update({
      status: "PENDING_REVIEW",
      reviewedBy: ADMIN_UID,
      reviewedAt: pastDate(400),
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    adminDb.collection("submissions").doc(drawSubId).update({
      status: "APPROVED",
      reviewFeedback: "Outstanding composition and brushwork.",
      reviewedBy: ADMIN_UID,
      reviewedAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );
});

// =============================================================================
// 12. Phase 5: /certificates (Owner-Only Read; Verified Admin-Only Issuance)
// =============================================================================
test("Phase 5 Certificates: only verified admins issue/revoke/delete; users read strictly their own certificates", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const certId = `cert_comp_1_${ALICE_UID}`;

  // Non-admin Alice CANNOT forge a certificate for herself
  await assertFails(
    aliceDb
      .collection("certificates")
      .doc(certId)
      .set(validCertificatePayload(ALICE_UID, "comp_1", ALICE_UID))
  );

  // Verified admin issues certificate to Alice -> succeeds
  await assertSucceeds(
    adminDb
      .collection("certificates")
      .doc(certId)
      .set(validCertificatePayload(ALICE_UID, "comp_1", ADMIN_UID))
  );

  // Alice can get and query her own certificates, but NOT unfiltered collection list
  await assertSucceeds(aliceDb.collection("certificates").doc(certId).get());
  await assertSucceeds(
    aliceDb.collection("certificates").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("certificates").get());

  // Bob CANNOT read Alice's certificate or list certificates
  await assertFails(bobDb.collection("certificates").doc(certId).get());
  await assertFails(
    bobDb.collection("certificates").where("userId", "==", ALICE_UID).get()
  );

  // Alice CANNOT tamper with or delete her certificate
  await assertFails(
    aliceDb.collection("certificates").doc(certId).update({
      badgeLabel: "Grand Champion",
      updatedAt: pastDate(300),
    })
  );
  await assertFails(aliceDb.collection("certificates").doc(certId).delete());

  // Verified admin can revoke, reinstate, list all, and delete certificates
  await assertSucceeds(adminDb.collection("certificates").get());
  await assertSucceeds(
    adminDb.collection("certificates").doc(certId).update({
      revoked: true,
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    adminDb.collection("certificates").doc(certId).update({
      revoked: false,
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(adminDb.collection("certificates").doc(certId).delete());
});

// =============================================================================
// 13. Phase 5: /adminAuditLogs (Verified Admin Append & Read; Strictly Immutable)
// =============================================================================
test("Phase 5 Admin Audit Logs: admin-only read/create; non-admins blocked; updates and deletes permanently denied", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const logId = "audit_2026_001";

  // Non-admin cannot create or read audit logs
  await assertFails(
    aliceDb.collection("adminAuditLogs").doc(logId).set(validAuditLogPayload(ALICE_UID))
  );
  await assertFails(aliceDb.collection("adminAuditLogs").get());

  // Admin cannot forge another adminUid in log payload
  await assertFails(
    adminDb.collection("adminAuditLogs").doc(logId).set(validAuditLogPayload(ALICE_UID))
  );

  // Verified admin appends valid audit log -> succeeds
  await assertSucceeds(
    adminDb.collection("adminAuditLogs").doc(logId).set(validAuditLogPayload(ADMIN_UID))
  );
  await assertSucceeds(adminDb.collection("adminAuditLogs").doc(logId).get());
  await assertSucceeds(adminDb.collection("adminAuditLogs").get());

  // Non-admin still cannot read created audit log
  await assertFails(aliceDb.collection("adminAuditLogs").doc(logId).get());

  // Audit logs are strictly immutable — even verified admins cannot update or delete them
  await assertFails(
    adminDb.collection("adminAuditLogs").doc(logId).update({
      summary: "Altered audit summary",
    })
  );
  await assertFails(adminDb.collection("adminAuditLogs").doc(logId).delete());
});

// =============================================================================
// 14. Phase 6: Winners Gallery & Performance Leaderboard Cloud Integrity
// =============================================================================
test("Phase 6 Winners & Leaderboard: admin writes enriched records + audit logs; users read public only and cannot tamper", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Seed parent competition required by winner referential integrity rule
  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_1").set(validCompetitionPayload(ADMIN_UID))
  );

  // Admin declares winner with Phase 6 display fields
  await assertSucceeds(
    adminDb.collection("winners").doc("win_phase6_1").set(
      validWinnerPayload("comp_1", ALICE_UID, ADMIN_UID, {
        competitionTitle: "Monsoon Watercolor Challenge",
        city: "Bengaluru, IN",
        judgeCitation: "Luminous wet-on-wet atmospheric glow and confident brushwork.",
        juryScore: 98.4,
        membershipTier: "FREE",
        imageUrl: "https://storage.googleapis.com/talentverse-demo/winner_1.jpg",
      })
    )
  );
  await assertSucceeds(
    adminDb.collection("adminAuditLogs").doc("audit_win_1").set(
      validAuditLogPayload(ADMIN_UID, {
        actionType: "WINNER_DECLARED",
        targetCollection: "winners",
        targetDocumentId: "win_phase6_1",
        summary: "Declared Alice 1st Place in Monsoon Watercolor Challenge",
      })
    )
  );

  // Admin records decimal leaderboard score + visual membership tier metadata
  await assertSucceeds(
    adminDb.collection("leaderboard").doc(`lb_${ALICE_UID}_drawing`).set(
      validLeaderboardPayload(ALICE_UID, ADMIN_UID, {
        score: 98.4,
        city: "Bengaluru, IN",
        competitionsEntered: 4,
        competitionsWon: 2,
        certificatesCount: 2,
        signatureWorkTitle: "Lanterns After Rain",
        membershipTier: "FREE",
      })
    )
  );
  await assertSucceeds(
    adminDb.collection("adminAuditLogs").doc("audit_lb_1").set(
      validAuditLogPayload(ADMIN_UID, {
        actionType: "LEADERBOARD_UPDATED",
        targetCollection: "leaderboard",
        targetDocumentId: `lb_${ALICE_UID}_drawing`,
        summary: "Recorded verified jury score 98.4 for Aarav Sen",
      })
    )
  );

  // Regular user can read published winners & public leaderboard
  await assertSucceeds(aliceDb.collection("winners").where("published", "==", true).get());
  await assertSucceeds(aliceDb.collection("leaderboard").where("publicVisible", "==", true).get());

  // Regular user CANNOT modify winner record or manipulate own leaderboard score/tier
  await assertFails(
    aliceDb.collection("winners").doc("win_phase6_1").update({
      applauseCount: 9999,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    aliceDb.collection("leaderboard").doc(`lb_${ALICE_UID}_drawing`).update({
      score: 999.9,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    aliceDb.collection("leaderboard").doc(`lb_${ALICE_UID}_drawing`).update({
      membershipTier: "PREMIUM",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(aliceDb.collection("leaderboard").doc(`lb_${ALICE_UID}_drawing`).delete());
});

// =============================================================================
// 15. Phase 6: Notifications (6 Categories, Private Ownership, Batch Mark-All-Read)
// =============================================================================
test("Phase 6 Notifications: supports all 6 categories, private owner read/batch mark-all-read/delete, and blocks cross-user access", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const types = [
    "REGISTRATION",
    "SUBMISSION",
    "NEW_COMPETITION",
    "DEADLINE",
    "WINNER",
    "CERTIFICATE",
  ];
  for (const type of types) {
    await assertSucceeds(
      adminDb
        .collection("notifications")
        .doc(`notif_${type.toLowerCase()}`)
        .set(
          validNotificationPayload(ALICE_UID, {
            type,
            title: `${type} Update`,
            message: `Verified cloud update for ${type}.`,
          })
        )
    );
  }

  // Alice can query her own private notifications
  await assertSucceeds(
    aliceDb.collection("notifications").where("userId", "==", ALICE_UID).get()
  );

  // Bob CANNOT read, update, or delete Alice's notifications
  await assertFails(bobDb.collection("notifications").doc("notif_winner").get());
  await assertFails(
    bobDb.collection("notifications").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(
    bobDb.collection("notifications").doc("notif_winner").update({
      unread: false,
      updatedAt: pastDate(200),
    })
  );
  await assertFails(bobDb.collection("notifications").doc("notif_winner").delete());

  // Non-admin CANNOT forge notifications for themselves or others
  await assertFails(
    aliceDb
      .collection("notifications")
      .doc("forged_notif")
      .set(validNotificationPayload(ALICE_UID))
  );

  // Alice performs atomic batch mark-all-as-read across her notifications
  const batch = aliceDb.batch();
  for (const type of types) {
    batch.update(aliceDb.collection("notifications").doc(`notif_${type.toLowerCase()}`), {
      unread: false,
      updatedAt: pastDate(100),
    });
  }
  await assertSucceeds(batch.commit());

  // Alice can delete her own notification
  await assertSucceeds(aliceDb.collection("notifications").doc("notif_deadline").delete());
});

// =============================================================================
// 16. Phase 6: Activity Feed Artworks & Atomic Duplicate-Like Prevention
// =============================================================================
test("Phase 6 Activity Feed: atomic single-like succeeds once; duplicate like and unauthorized featuring fail", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const artRef = adminDb.collection("artworks").doc("art_phase6_1");

  await assertSucceeds(
    artRef.set(
      validArtworkPayload(ALICE_UID, {
        artistTier: "FREE",
        competitionTitle: "Monsoon Watercolor Challenge",
        likeCount: 0,
      })
    )
  );

  // Bob executes atomic like batch (like receipt + likeCount + 1) -> succeeds once
  const firstLikeBatch = bobDb.batch();
  firstLikeBatch.set(
    bobDb.collection("artworks").doc("art_phase6_1").collection("likes").doc(BOB_UID),
    {
      artworkId: "art_phase6_1",
      userId: BOB_UID,
      createdAt: pastDate(300),
    }
  );
  firstLikeBatch.update(bobDb.collection("artworks").doc("art_phase6_1"), {
    likeCount: 1,
    updatedAt: pastDate(300),
  });
  await assertSucceeds(firstLikeBatch.commit());

  // Bob tries to like the same artwork a second time -> DENIED (duplicate prevention)
  const duplicateLikeBatch = bobDb.batch();
  duplicateLikeBatch.set(
    bobDb.collection("artworks").doc("art_phase6_1").collection("likes").doc(BOB_UID),
    {
      artworkId: "art_phase6_1",
      userId: BOB_UID,
      createdAt: pastDate(200),
    }
  );
  duplicateLikeBatch.update(bobDb.collection("artworks").doc("art_phase6_1"), {
    likeCount: 2,
    updatedAt: pastDate(200),
  });
  await assertFails(duplicateLikeBatch.commit());

  // Standalone likeCount inflation without creating /likes/{uid} -> DENIED
  await assertFails(
    aliceDb.collection("artworks").doc("art_phase6_1").update({
      likeCount: 2,
      updatedAt: pastDate(150),
    })
  );

  // Non-admin CANNOT feature artwork; verified admin CAN feature artwork
  await assertFails(
    aliceDb.collection("artworks").doc("art_phase6_1").update({
      featured: true,
      updatedAt: pastDate(120),
    })
  );
  await assertSucceeds(
    adminDb.collection("artworks").doc("art_phase6_1").update({
      featured: true,
      updatedAt: pastDate(100),
    })
  );
});

// =============================================================================
// 17. Phase 6: Premium Membership History & Server-Verified Exclusive Theme Gating
// =============================================================================
test("Phase 6 Premium: history is read-only; exclusive themes require active non-expired server-verified Premium", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceProfileRef = aliceDb.collection("users").doc(ALICE_UID);

  // Create Alice's profile on Free tier
  await assertSucceeds(aliceProfileRef.set(validProfilePayload(ALICE_UID)));

  // Free user CAN choose CLASSIC_STUDIO, but is DENIED exclusive Premium themes
  await assertSucceeds(
    aliceProfileRef.update({
      selectedProfileTheme: "CLASSIC_STUDIO",
      updatedAt: pastDate(900),
    })
  );
  await assertFails(
    aliceProfileRef.update({
      selectedProfileTheme: "MIDNIGHT_AURORA",
      updatedAt: pastDate(850),
    })
  );
  await assertFails(
    aliceProfileRef.update({
      selectedProfileTheme: "ROYAL_AMBER",
      updatedAt: pastDate(800),
    })
  );

  // Server-seed ACTIVE non-expired Premium membership + billing history for Alice
  const futureExpiry = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("memberships").doc(ALICE_UID).set(
      validMembershipPayload(ALICE_UID, {
        startedAt: pastDate(86400000),
        expiresAt: futureExpiry,
        currentPeriodEnd: futureExpiry,
        autoRenewing: true,
        priceDisplay: "₹29/month",
      })
    );
    await ctx
      .firestore()
      .collection("memberships")
      .doc(ALICE_UID)
      .collection("history")
      .doc("hist_2026_12")
      .set({
        userId: ALICE_UID,
        eventType: "RENEWAL",
        planId: "talentverse_premium_monthly",
        status: "ACTIVE",
        amountDisplay: "₹29",
        billingProvider: "GOOGLE_PLAY_BILLING",
        periodStart: pastDate(86400000),
        periodEnd: futureExpiry,
        createdAt: pastDate(86400000),
      });
  });

  // Owner and admin can read history; Bob cannot; ZERO clients (even admin) can write history
  await assertSucceeds(
    aliceDb.collection("memberships").doc(ALICE_UID).collection("history").get()
  );
  await assertSucceeds(
    adminDb.collection("memberships").doc(ALICE_UID).collection("history").get()
  );
  await assertFails(
    bobDb.collection("memberships").doc(ALICE_UID).collection("history").get()
  );
  await assertFails(
    aliceDb
      .collection("memberships")
      .doc(ALICE_UID)
      .collection("history")
      .doc("forged_hist")
      .set({ userId: ALICE_UID, eventType: "ACTIVATED", status: "ACTIVE" })
  );
  await assertFails(
    adminDb
      .collection("memberships")
      .doc(ALICE_UID)
      .collection("history")
      .doc("admin_hist")
      .set({ userId: ALICE_UID, eventType: "ACTIVATED", status: "ACTIVE" })
  );

  // Now that Alice has active non-expired server-verified Premium, exclusive themes SUCCEED
  await assertSucceeds(
    aliceProfileRef.update({
      selectedProfileTheme: "MIDNIGHT_AURORA",
      updatedAt: pastDate(600),
    })
  );
  await assertSucceeds(
    aliceProfileRef.update({
      selectedProfileTheme: "ROYAL_AMBER",
      updatedAt: pastDate(500),
    })
  );

  // Invalid theme preset name is still rejected even for Premium users
  await assertFails(
    aliceProfileRef.update({
      selectedProfileTheme: "HACKED_THEME",
      updatedAt: pastDate(450),
    })
  );

  // Server updates Alice's membership to EXPIRED timestamp -> exclusive themes are DENIED again
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("memberships").doc(ALICE_UID).set(
      validMembershipPayload(ALICE_UID, {
        status: "ACTIVE",
        expiresAt: pastDate(60000),
        currentPeriodEnd: pastDate(60000),
      })
    );
  });
  await assertFails(
    aliceProfileRef.update({
      selectedProfileTheme: "EMERALD_ATELIER",
      updatedAt: pastDate(300),
    })
  );
  // Reverting to CLASSIC_STUDIO still succeeds after expiry
  await assertSucceeds(
    aliceProfileRef.update({
      selectedProfileTheme: "CLASSIC_STUDIO",
      updatedAt: pastDate(200),
    })
  );
});

// =============================================================================
// 18. Phase 7: Owner-Only FCM Device Tokens (/users/{uid}/fcmTokens/{tokenId})
// =============================================================================
test("Phase 7 FCM Tokens: strictly owner-only CRUD, strict payload validation, zero cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const tokenDocId = "fcm_a1b2c3d4e5f60718293a4b5c6d7e8f9012345678";
  const validTokenPayload = {
    userId: ALICE_UID,
    token: "eValidFcmRegistrationToken_0123456789abcdefghijklmnopqrstuvwxyz",
    platform: "ANDROID",
    appVersion: "1.0",
    sdkInt: 34,
    active: true,
    createdAt: pastDate(5000),
    updatedAt: pastDate(5000),
  };

  const aliceTokenRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("fcmTokens")
    .doc(tokenDocId);

  // Alice can create, read, list, update, and delete her own device token
  await assertSucceeds(aliceTokenRef.set(validTokenPayload));
  await assertSucceeds(aliceTokenRef.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcmTokens").get()
  );
  await assertSucceeds(
    aliceTokenRef.update({
      active: true,
      sdkInt: 35,
      updatedAt: pastDate(1000),
    })
  );

  // Unauthenticated and other users (Bob) CANNOT read, list, create, update, or delete Alice's tokens
  const bobViewOfAliceToken = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("fcmTokens")
    .doc(tokenDocId);

  await assertFails(bobViewOfAliceToken.get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fcmTokens").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fcmTokens")
      .doc("fcm_spoofed_0123456789")
      .set({ ...validTokenPayload, userId: ALICE_UID })
  );
  await assertFails(bobViewOfAliceToken.delete());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fcmTokens")
      .doc(tokenDocId)
      .get()
  );

  // Invalid payloads rejected: short token, invalid platform, spoofed userId, ghost field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fcmTokens")
      .doc("fcm_short_token")
      .set({ ...validTokenPayload, token: "short" })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fcmTokens")
      .doc("fcm_bad_platform")
      .set({ ...validTokenPayload, platform: "WEB" })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fcmTokens")
      .doc("fcm_ghost_field")
      .set({ ...validTokenPayload, isAdmin: true })
  );

  // Token cleanup on sign-out / rotation succeeds for owner
  await assertSucceeds(aliceTokenRef.delete());
});

// =============================================================================
// 19. Phase 7 Security Audit: Private Submissions Remain Strictly Non-Public
// =============================================================================
test("Phase 7 Audit: private submissions (pending, approved, rejected) are never readable by other non-admin users", async () => {
  await seedAdminMarker(ADMIN_UID);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    adminDb.collection("competitions").doc("comp_priv").set(validCompetitionPayload(ADMIN_UID))
  );
  await assertSucceeds(
    aliceDb
      .collection("registrations")
      .doc(`comp_priv_${ALICE_UID}`)
      .set(validRegistrationPayload("comp_priv", ALICE_UID))
  );
  const subId = `comp_priv_${ALICE_UID}`;
  await assertSucceeds(
    aliceDb
      .collection("submissions")
      .doc(subId)
      .set(validSubmissionPayload("comp_priv", ALICE_UID))
  );

  // Admin approves Alice's submission
  await assertSucceeds(
    adminDb.collection("submissions").doc(subId).update({
      status: "APPROVED",
      reviewedBy: ADMIN_UID,
      reviewedAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );

  // Alice and Admin can read it; Bob CANNOT get or unfiltered-list Alice's submission
  await assertSucceeds(aliceDb.collection("submissions").doc(subId).get());
  await assertSucceeds(adminDb.collection("submissions").doc(subId).get());
  await assertFails(bobDb.collection("submissions").doc(subId).get());
  await assertFails(bobDb.collection("submissions").get());
});




