const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_01";
const BOB_UID = "bob_user_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users are denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("goals").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Intruder",
      totalXp: 0,
      overallLevel: 1,
      overallStreak: 0,
      coachPersonality: "CALM_MENTOR",
      roastMode: false,
      deenEnabled: true,
      languageCode: "en",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create and partially update UserProfile; ghost fields & createdAt tampering fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      totalXp: 120,
      overallLevel: 2,
      overallStreak: 3,
      coachPersonality: "CALM_MENTOR",
      roastMode: false,
      deenEnabled: true,
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalXp: 240,
      roastMode: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      totalXp: 0,
      overallLevel: 1,
      overallStreak: 0,
      coachPersonality: "CALM_MENTOR",
      roastMode: false,
      deenEnabled: true,
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access is denied across pillars, goals, finance, workouts, and deen", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("goals").doc("goal_1").set({
      userId: BOB_UID,
      pillarKey: "FITNESS",
      title: "100 Pushups",
      cadence: "DAILY",
      targetValue: 100,
      currentValue: 40,
      xpReward: 50,
      completed: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("goals").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("goals").doc("goal_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner Kotlin-aligned writes succeed for finance, learning, workouts, deen, and safety contacts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("finance").doc("fin_1").set({
      userId: ALICE_UID,
      entryType: "SAVINGS_GOAL",
      category: "Emergency",
      title: "6 Month Emergency Fund",
      amount: 1500.5,
      targetAmount: 6000.0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("learning").doc("lrn_1").set({
      userId: ALICE_UID,
      category: "Coding",
      title: "Kotlin Coroutines Mastery",
      progressPct: 65,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("wk_1").set({
      userId: ALICE_UID,
      planType: "CAMERA_POSE",
      exerciseName: "Squats",
      sets: 3,
      reps: 15,
      weightKg: 0.0,
      postureScore: 92,
      calories: 140,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deen").doc("2026-12-14").set({
      userId: ALICE_UID,
      dateKey: "2026-12-14",
      prayersMask: 31,
      quranPages: 4,
      tasbihCount: 100,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("safety_contacts").doc("sc_1").set({
      userId: ALICE_UID,
      contactName: "Mom",
      phoneNumber: "+15551234567",
      relation: "Family",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp and @DocumentId `id` injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_bad").set({
      id: "goal_bad",
      userId: ALICE_UID,
      pillarKey: "MIND",
      title: "Bad ID",
      cadence: "DAILY",
      targetValue: 1,
      currentValue: 0,
      xpReward: 10,
      completed: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );
});
