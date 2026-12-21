const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_garden_123";
const BOB_UID = "bob_garden_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: "Maya",
    email: "maya@example.com",
    completedLevels: { "1": 3, "2": 2 },
    currentLevel: 3,
    highestEndlessStage: 4,
    onboardingCompleted: true,
    freePondTheme: "MORNING",
    lastCompletedDailyKey: "2026-12-20",
    totalDailyBlooms: 5,
    dailyStreak: 2,
    harmonicBloomsCount: 12,
    gameWorld: "CLASSIC_GARDEN",
    audioMode: "MUSIC_AND_EFFECTS",
    musicVolume: 0.68,
    sfxVolume: 0.78,
    ambientVolume: 0.58,
    hapticsEnabled: true,
    reducedMotion: false,
    highContrast: false,
    batterySaver30Fps: false,
    preferredTheme: "TWILIGHT",
    flowerStyle: "LOTUS",
    particleStyle: "FIREFLIES",
    koiStyle: "CLASSIC_POND",
    soundscapeStyle: "TRANQUIL_POND",
    acousticEnsemble: "FELT_PIANO",
    ownedProductIds: ["pack_endless_garden"],
    createdAt: now,
    updatedAt: now,
    settingsUpdatedAt: now,
    ...overrides,
  };
}

function validPurchase(uid, overrides = {}) {
  return {
    userId: uid,
    productId: "pack_endless_garden",
    productTitle: "Endless Garden",
    orderId: "GPA-3310-1234-5678",
    priceDisplay: "₹99",
    status: "PURCHASED",
    purchasedAt: new Date(Date.now() - 1000),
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

test("Unauthenticated user cannot read or write user profiles or purchases", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("purchases").get());
});

test("Owner can create, read, and partially update their own profile; listing /users is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Progress partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      completedLevels: { "1": 3, "2": 3, "3": 2 },
      currentLevel: 4,
      highestEndlessStage: 7,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Settings partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      musicVolume: 0.45,
      audioMode: "AMBIENT_ONLY",
      settingsUpdatedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Entitlements mirror update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ownedProductIds: ["pack_endless_garden", "ripple_garden_full_unlock"],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Profile rejects cross-user access, ghost fields, invalid product IDs, future timestamps, and createdAt mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ currentLevel: 10 }));

  // Ghost field & extra @DocumentId field
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, { id: ALICE_UID })));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ isAdmin: true }));

  // Invalid product ID & oversized volume & future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ownedProductIds: ["fake_free_unlock"],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      musicVolume: 1.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can list empty or populated purchase history, create entries, refresh status, and cannot delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const purchasesRef = aliceDb.collection("users").doc(ALICE_UID).collection("purchases");

  // Empty subcollection list must succeed
  await assertSucceeds(purchasesRef.get());

  // Create valid purchase entry
  await assertSucceeds(purchasesRef.doc("ord_endless_01").set(validPurchase(ALICE_UID)));
  await assertSucceeds(purchasesRef.get());

  // Refresh status allowed
  await assertSucceeds(purchasesRef.doc("ord_endless_01").update({ status: "RESTORED" }));

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("purchases").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("purchases").doc("spoof").set(validPurchase(ALICE_UID))
  );

  // Deleting immutable purchase record denied
  await assertFails(purchasesRef.doc("ord_endless_01").delete());

  // Invalid productId denied
  await assertFails(purchasesRef.doc("bad_sku").set(validPurchase(ALICE_UID, { productId: "unknown_sku" })));
});
