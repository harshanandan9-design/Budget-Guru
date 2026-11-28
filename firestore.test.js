const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Aarav",
    monthlyWorkHours: 160,
    currencyCode: "INR",
    emergencyTargetMonths: 6,
    hasHealthInsurance: true,
    hasTermLifeInsurance: false,
    hasDisabilityCover: false,
    healthCoverAmount: 500000.0,
    termCoverAmount: 0.0,
    xp: 0,
    streakDays: 1,
    resistedImpulseCount: 0,
    unlockedBadges: [],
    onboardingCompleted: false,
    allocationNecessitiesPct: 40,
    allocationUsefulPct: 20,
    allocationWantsPct: 15,
    allocationLuxuryPct: 10,
    allocationFuturePct: 15,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user: denied across profile and all subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("cash_flows").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("future_purchases").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("goals").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("purchase_checks").get());
});

test("Owner: profile create, partial updates, and security guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID, created)));

  // Partial update: onboarding & work hours
  await assertSucceeds(
    profileRef.update({
      monthlyWorkHours: 176,
      onboardingCompleted: true,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Partial update: cached AI insights
  await assertSucceeds(
    profileRef.update({
      cachedInsightObservation: "Savings rate is 20%.",
      cachedInsightRisk: "No term insurance yet.",
      cachedInsightOpportunity: "Increase ETF SIP.",
      cachedInsightReminder: "Stay under wants budget.",
      cachedInsightMotivation: "Great start!",
      cachedInsightHash: "hash_v1",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Partial update: gamification XP & badges
  await assertSucceeds(
    profileRef.update({
      xp: 120,
      streakDays: 3,
      resistedImpulseCount: 1,
      unlockedBadges: ["FIRST_STEP", "IMPULSE_SLAYER"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject createdAt tampering
  await assertFails(
    profileRef.update({
      xp: 999,
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      xp: 200,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner: subcollections CRUD, @DocumentId exclusion, and terminal purchase_checks lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 10000);
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);

  // CashFlowItem
  const cfRef = userDoc.collection("cash_flows").doc("cf_1");
  await assertSucceeds(
    cfRef.set({
      userId: ALICE_UID,
      title: "Primary Salary",
      groupType: "INCOME",
      category: "Salary",
      monthlyAmount: 100000.0,
      balanceAmount: 0.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(userDoc.collection("cash_flows").get());

  // Reject extra @DocumentId "id" key
  await assertFails(
    userDoc.collection("cash_flows").doc("cf_bad").set({
      id: "cf_bad",
      userId: ALICE_UID,
      title: "Bad",
      groupType: "INCOME",
      category: "Salary",
      monthlyAmount: 1000.0,
      balanceAmount: 0.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // BudgetExpense
  await assertSucceeds(
    userDoc.collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Groceries",
      bucket: "NECESSITIES",
      amount: 2500.0,
      note: "Weekly essentials",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // FuturePurchaseItem
  const fpRef = userDoc.collection("future_purchases").doc("fp_1");
  await assertSucceeds(
    fpRef.set({
      userId: ALICE_UID,
      title: "MacBook Pro",
      cost: 80000.0,
      savedAmount: 20000.0,
      priority: "HIGH",
      targetDate: "2027-06-01",
      status: "SAVING",
      notes: "Work upgrade",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    fpRef.update({
      savedAmount: 35000.0,
      status: "SAVING",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // WealthGoal
  await assertSucceeds(
    userDoc.collection("goals").doc("goal_1").set({
      userId: ALICE_UID,
      title: "Home Down Payment",
      goalType: "HOUSE",
      targetAmount: 1500000.0,
      currentAmount: 300000.0,
      targetYear: 2030,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // PurchaseCheckRecord + terminal lock
  const pcRef = userDoc.collection("purchase_checks").doc("pc_1");
  await assertSucceeds(
    pcRef.set({
      userId: ALICE_UID,
      itemName: "Noise Cancelling Headphones",
      cost: 25000.0,
      hoursOfWork: 40.0,
      classification: "WANT",
      verdict: "DELAY",
      reasoning: "Wait 30 days to verify need.",
      outcome: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    pcRef.update({
      outcome: "RESISTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Terminal state locked: cannot mutate once RESISTED
  await assertFails(
    pcRef.update({
      outcome: "BOUGHT",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's data", async () => {
  const ts = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const aliceDoc = context.firestore().collection("users").doc(ALICE_UID);
    await aliceDoc.set(validProfilePayload(ALICE_UID, ts));
    await aliceDoc.collection("cash_flows").doc("cf_1").set({
      userId: ALICE_UID,
      title: "Salary",
      groupType: "INCOME",
      category: "Salary",
      monthlyAmount: 100000.0,
      balanceAmount: 0.0,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceFromBob = bobDb.collection("users").doc(ALICE_UID);

  await assertFails(aliceFromBob.get());
  await assertFails(aliceFromBob.update({ xp: 500, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceFromBob.collection("cash_flows").get());
  await assertFails(
    aliceFromBob.collection("cash_flows").doc("cf_bob").set({
      userId: BOB_UID,
      title: "Injected",
      groupType: "INCOME",
      category: "Other",
      monthlyAmount: 10.0,
      balanceAmount: 0.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
