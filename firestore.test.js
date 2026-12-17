const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    uid,
    displayName: "Wave Listener",
    tagline: "Neon Vibes",
    avatarSeed: "aurora",
    email: "alice@example.com",
    photoURL: "https://lh3.googleusercontent.com/a/example-photo",
    avatarType: "google",
    selectedAvatarId: "aurora",
    startupAnimation: "wave_motion",
    favorites: [1, 2, 5],
    streakDays: 18,
    longestStreakDays: 42,
    totalListeningSeconds: 460800,
    liveSessionsCount: 12,
    eqKnobs: [50, 55, 60, 50, 50],
    lastSyncedAt: Date.now() - 1000,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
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

test("Unauthenticated user: cannot read, list, or write user documents", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );
});

test("Authenticated owner: valid Kotlin create, full update, and partial avatar update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserPayload(ALICE_UID, { createdAt: created, updatedAt: created }))
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update mirroring FirestoreSyncService.updateAvatarPreference
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoURL: "https://lh3.googleusercontent.com/a/example-photo",
      avatarType: "preset",
      selectedAvatarId: "wave",
      lastSyncedAt: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update mirroring FirestoreSyncService.updateStartupAnimationPreference
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      startupAnimation: "classic",
      lastSyncedAt: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full update mirroring FirestoreSyncService.saveUserData update branch
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Neon DJ",
      tagline: "Synthwave All Night",
      avatarSeed: "eclipse",
      email: "alice@example.com",
      photoURL: "https://lh3.googleusercontent.com/a/example-photo",
      avatarType: "preset",
      selectedAvatarId: "eclipse",
      favorites: [1, 2, 5, 9],
      streakDays: 19,
      longestStreakDays: 42,
      totalListeningSeconds: 461400,
      liveSessionsCount: 13,
      eqKnobs: [60, 55, 70, 50, 50],
      lastSyncedAt: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: legacy document without avatar fields can add avatar fields", async () => {
  const now = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Legacy User",
      tagline: "Old Vibes",
      avatarSeed: "NeonBoy",
      email: "alice@example.com",
      favorites: [1],
      streakDays: 1,
      longestStreakDays: 2,
      totalListeningSeconds: 100,
      liveSessionsCount: 1,
      eqKnobs: [50, 50, 50, 50, 50],
      lastSyncedAt: Date.now() - 10000,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoURL: "https://lh3.googleusercontent.com/a/new-photo",
      avatarType: "google",
      selectedAvatarId: "aurora",
      lastSyncedAt: Date.now() - 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: rejects invalid avatarType, invalid selectedAvatarId, oversized photoURL, immutable fields, shadow fields, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserPayload(ALICE_UID, { createdAt: created, updatedAt: created }))
  );

  // Invalid avatarType rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatarType: "arbitrary_type",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid selectedAvatarId rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedAvatarId: "cartoon_dog",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid startupAnimation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      startupAnimation: "fireworks_ultra",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Oversized photoURL rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoURL: "https://example.com/" + "a".repeat(1100),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow update field (isAdmin) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future User",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Oversized displayName rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "A".repeat(150),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated user: cannot read, list, write, update avatar, or delete another user's document", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .set(validUserPayload(BOB_UID, { email: "bob@example.com" }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      avatarType: "preset",
      selectedAvatarId: "eclipse",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());
});

test("Authenticated user: cannot spoof uid field in document creation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserPayload(BOB_UID))
  );
});

test("Authenticated owner: can delete own document", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});
