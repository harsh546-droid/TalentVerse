# Security Summary

## Scope of Review
Audited all Firebase security boundaries, authentication flows, media upload rules, push notification token handling, and trusted backend modules across TalentVerse (`com.aistudio.talentverse.qrxmvd`):
- `/firestore.rules` & `/firebase-blueprint.json` & `/firestore.indexes.json`
- `/storage.rules`
- `/functions/src/index.ts`
- `/app/src/main/AndroidManifest.xml`
- `/app/src/main/java/com/example/MainActivity.kt`
- `/app/src/main/java/com/example/data/auth/GoogleCredentialAuthHelper.kt`
- `/app/src/main/java/com/example/data/notifications/FcmTokenManager.kt`
- `/app/src/main/java/com/example/data/notifications/TalentVerseFirebaseMessagingService.kt`
- `/app/src/main/java/com/example/data/notifications/FcmNavigationTarget.kt`
- `/app/src/main/java/com/example/data/repository/FirestoreTalentVerseRepository.kt`

## Vulnerabilities Identified & Resolved
1. **FCM Device Token Isolation & Sign-Out Leakage Prevention**:
   - Added strict owner-only Firestore rules for `/users/{userId}/fcmTokens/{tokenId}` with exact key allowlisting (`userId`, `token`, `platform`, `appVersion`, `sdkInt`, `active`, `createdAt`, `updatedAt`), token length/platform (`ANDROID`) validation, and SHA-256 hashed document IDs (`fcm_<40hex>`) so raw FCM tokens never appear in document paths.
   - Updated `signOutFromTalentVerse` to unregister and delete the outgoing user's device token from Firestore *before* revoking Firebase Auth credentials, preventing cross-account push delivery on shared devices.
2. **Deep-Link Payload Hardening**:
   - Added strict regex ID validation (`^[a-zA-Z0-9_-]{1,128}$`) and bounded profile tab range checks (`0..3`) in `FcmNavigationTarget` to prevent malformed notification payloads from injecting unexpected navigation routes.
   - Marked `TalentVerseFirebaseMessagingService` as `android:exported="false"` in `AndroidManifest.xml`.
3. **Cloud Functions Schema & Fail-Closed Enforcement**:
   - Aligned `/functions/src/index.ts` preference keys, `deliveryChannel` (`FCM_PUSH`), `actionType` (`WINNER_DECLARED`), and named Firestore database ID (`ai-studio-android-talentve-7971ecf6-fba5-4a70-96d5-b3e269713e96`) 1:1 with `firestore.rules`.
   - Enforced fail-closed Google Play Billing entitlement verification (`verifyPlayBillingSubscription` rejects requests with `failed-precondition` when Play Developer API secrets are absent; never grants simulated Premium).

## Safeguards Verified
- **Default Deny**: Both `firestore.rules` and `storage.rules` enforce global `allow read, write: if false;` catch-alls.
- **Zero-Trust Auth & Admin Boundaries**: Real Google Sign-In via Jetpack Credential Manager (no `signInAnonymously()`). Admin privileges require server-managed `/admins/{uid}` markers or verified owner email (`email_verified == true`), never client-writable user fields.
- **Private-by-Default Submissions**: Both Firestore `/submissions/{submissionId}` and Storage `/submissions/{userId}/{competitionId}/{submissionId}/{fileName}` allow access strictly to the submitting owner or verified admins. Category MIME & size limits (Drawing JPG/JPEG/PNG <= 15 MB; Audio MP3/WAV <= 25 MB; videos rejected) are enforced in client, Storage rules, and Firestore rules.
- **Tamper-Proof Leaderboards, Winners, Certificates & Memberships**: Client writes to `/memberships` and `/memberships/{uid}/history` are blocked completely (`if false`); `/winners`, `/leaderboard`, `/certificates`, and `/adminAuditLogs` (append-only) are restricted strictly to verified admins/backend. Premium membership never grants ranking advantages.
- **Emulator Rules Verification**: All **21 / 21** Firestore Local Emulator security tests in `firestore.test.js` passed (`0` failures), and `firestore.rules` was deployed to the live named database.
