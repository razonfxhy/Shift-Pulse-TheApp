const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_foodi_bd_123";
const BOB_UID = "bob_foodi_bd_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated user cannot read or write shifts, orders, or quests", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/shifts`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/orders`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/quests`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_1").set({
      userId: ALICE_UID,
      platform: "Foodi",
      startedAtMillis: Date.now() - 3600000,
      status: "active",
      notes: "",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Authenticated owner: valid Shift, Order, and Quest create & full edit lifecycle succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const startMs = Date.now() - 7200000;
  const endMs = Date.now() - 1000;

  // 1. Create active shift and a second completed shift
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_1").set({
      userId: ALICE_UID,
      platform: "Foodi",
      startedAtMillis: startMs,
      status: "active",
      notes: "Gulshan dinner rush",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_2").set({
      userId: ALICE_UID,
      platform: "Foodi",
      startedAtMillis: startMs - 86400000,
      endedAtMillis: startMs - 82800000,
      status: "completed",
      notes: "Dhanmondi missed shift",
      createdAt: created,
      updatedAt: created,
    })
  );

  // 2. Create delivery order linked to shift_1
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("order_1").set({
      userId: ALICE_UID,
      shiftId: "shift_1",
      platform: "Foodi",
      merchantName: "Kacchi Bhai",
      basePayCents: 6500,
      tipCents: 3000,
      completedAtMillis: Date.now() - 3600000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 3. Edit order including reassigning to shift_2
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("order_1").update({
      shiftId: "shift_2",
      merchantName: "Sultan's Dine",
      basePayCents: 7500,
      tipCents: 5000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. End active shift & edit completed shift times/platform
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_1").update({
      status: "completed",
      endedAtMillis: endMs,
      notes: "Great tips in Banani",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_1").update({
      platform: "Foodpanda",
      startedAtMillis: startMs - 600000,
      endedAtMillis: endMs - 300000,
      notes: "Corrected start & end time",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Recall completed shift back to active (removing endedAtMillis)
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_1").update({
      status: "active",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_1").set({
      userId: ALICE_UID,
      platform: "Foodpanda",
      startedAtMillis: startMs - 600000,
      status: "active",
      notes: "Recalled live",
      createdAt: created,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // 5. Create quest, claim it, and edit claimed quest fields
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/quests`).doc("quest_1").set({
      userId: ALICE_UID,
      title: "Dhaka Weekend 10-Drop Quest",
      platform: "Foodi",
      targetDeliveries: 2,
      completedDeliveries: 1,
      bonusAmountCents: 50000,
      status: "in_progress",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/quests`).doc("quest_1").update({
      completedDeliveries: 2,
      status: "claimed",
      earnedAtMillis: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/quests`).doc("quest_1").update({
      title: "Dhaka Weekend 10-Drop Bonus (Edited)",
      bonusAmountCents: 60000,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // 6. Foodi Daily Ladder quest & editable questSettings
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/questSettings`).doc("foodi_daily").set({
      userId: ALICE_UID,
      tiers: [
        { targetDrops: 4, bonusCents: 3000 },
        { targetDrops: 7, bonusCents: 7000 },
        { targetDrops: 30, bonusCents: 65000 },
      ],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/quests`).doc("daily_2026_11_22").set({
      userId: ALICE_UID,
      title: "Foodi Daily Quest • Nov 22",
      platform: "Foodi",
      questType: "daily_ladder",
      dayKey: "2026-11-22",
      targetDeliveries: 13,
      completedDeliveries: 12,
      bonusAmountCents: 14000,
      status: "claimed",
      earnedAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user isolation: Alice cannot access or mutate Bob's data", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection(`users/${BOB_UID}/shifts`).doc("bob_shift").set({
      userId: BOB_UID,
      platform: "Foodi",
      startedAtMillis: Date.now() - 5000000,
      status: "active",
      notes: "",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection(`users/${BOB_UID}/orders`).doc("bob_order").set({
      userId: BOB_UID,
      shiftId: "bob_shift",
      platform: "Foodi",
      merchantName: "Chillox",
      basePayCents: 5000,
      tipCents: 2000,
      completedAtMillis: Date.now() - 2000000,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection(`users/${BOB_UID}/quests`).doc("bob_quest").set({
      userId: BOB_UID,
      title: "Bob Quest",
      platform: "Foodi",
      targetDeliveries: 5,
      completedDeliveries: 2,
      bonusAmountCents: 30000,
      status: "in_progress",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/shifts`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/shifts`).doc("bob_shift").get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/orders`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/quests`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/orders`).doc("bob_order").update({
      tipCents: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/shifts`).doc("bob_shift").delete());
});

test("Validation bounds, orphan prevention, ghost fields, and timestamp checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const startMs = Date.now() - 5000000;

  // Reject order referencing non-existent shift (orphan guard)
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("orphan_order").set({
      userId: ALICE_UID,
      shiftId: "nonexistent_shift",
      platform: "Foodi",
      merchantName: "Star Kabab",
      basePayCents: 5000,
      tipCents: 2000,
      completedAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_valid").set({
      userId: ALICE_UID,
      platform: "Foodi",
      startedAtMillis: startMs,
      status: "active",
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid shiftId reassignment on order
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("order_valid").set({
      userId: ALICE_UID,
      shiftId: "shift_valid",
      platform: "Foodi",
      merchantName: "Takeout",
      basePayCents: 6000,
      tipCents: 2000,
      completedAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("order_valid").update({
      shiftId: "missing_shift",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject negative tipCents
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("bad_tip").set({
      userId: ALICE_UID,
      shiftId: "shift_valid",
      platform: "Foodi",
      merchantName: "Takeout",
      basePayCents: 5000,
      tipCents: -100,
      completedAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp spoofing
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("future_ts").set({
      userId: ALICE_UID,
      shiftId: "shift_valid",
      platform: "Foodi",
      merchantName: "Takeout",
      basePayCents: 5000,
      tipCents: 2000,
      completedAtMillis: Date.now() - 1000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Reject ending shift before it started
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_valid").update({
      status: "completed",
      endedAtMillis: startMs - 1000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("VaultTransactions: owner deposit/disbursement/edit/delete succeed; cross-user and invalid inputs fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/vaultTransactions`).get());

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v1").set({
      userId: ALICE_UID,
      type: "deposit",
      amountCents: 120000,
      occurredAtMillis: Date.now() - 3600000,
      note: "End of day Foodi reserve",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v2").set({
      userId: ALICE_UID,
      type: "disbursement",
      amountCents: 50000,
      occurredAtMillis: Date.now() - 1000,
      note: "bKash cashout",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v1").update({
      amountCents: 135000,
      note: "Updated reserve amount",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection(`users/${ALICE_UID}/vaultTransactions`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v1").delete());

  // Reject zero or negative amount and invalid type
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v_bad").set({
      userId: ALICE_UID,
      type: "deposit",
      amountCents: 0,
      occurredAtMillis: Date.now() - 1000,
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v_bad_type").set({
      userId: ALICE_UID,
      type: "transfer",
      amountCents: 10000,
      occurredAtMillis: Date.now() - 1000,
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v3_settlement").set({
      userId: ALICE_UID,
      type: "deposit",
      amountCents: 120000,
      grossAmountCents: 145000,
      expenseAmountCents: 25000,
      expenseSummary: "Fuel TK 150, Food TK 100",
      settledForDayKey: "2026-12-16",
      occurredAtMillis: Date.now() - 1800000,
      note: "Morning 6 AM cash settlement",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v3_settlement").update({
      expenseAmountCents: 30000,
      amountCents: 115000,
      expenseSummary: "Fuel TK 200, Food TK 100",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v_bad_exp").set({
      userId: ALICE_UID,
      type: "deposit",
      amountCents: 10000,
      expenseAmountCents: -500,
      occurredAtMillis: Date.now() - 1000,
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v2").delete()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/vaultTransactions`).doc("v3_settlement").delete()
  );
});

test("LentRecords: owner create, partial repayment, mark returned, cross-user isolation, and bounds succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const lentAt = Date.now() - 86400000;
  const dueBackAt = Date.now() + 5 * 86400000;

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/lentRecords`).get());

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/lentRecords`).doc("lent_1").set({
      userId: ALICE_UID,
      borrowerName: "Rahim Bhai",
      borrowerPhone: "01700000000",
      amountCents: 200000,
      returnedAmountCents: 0,
      lentAtMillis: lentAt,
      dueBackAtMillis: dueBackAt,
      status: "outstanding",
      note: "Bike repair help",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial repayment keeps status outstanding without returnedAtMillis
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/lentRecords`).doc("lent_1").update({
      returnedAmountCents: 50000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Mark fully returned with returnedAtMillis
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/lentRecords`).doc("lent_1").update({
      returnedAmountCents: 200000,
      status: "returned",
      returnedAtMillis: Date.now() - 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/lentRecords`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/lentRecords`).doc("lent_1").delete());

  // Reject dueBackAtMillis earlier than lentAtMillis
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/lentRecords`).doc("lent_bad_date").set({
      userId: ALICE_UID,
      borrowerName: "Karim",
      borrowerPhone: "",
      amountCents: 50000,
      returnedAmountCents: 0,
      lentAtMillis: lentAt,
      dueBackAtMillis: lentAt - 1000,
      status: "outstanding",
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject returnedAmountCents exceeding amountCents
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/lentRecords`).doc("lent_bad_repay").set({
      userId: ALICE_UID,
      borrowerName: "Karim",
      borrowerPhone: "",
      amountCents: 50000,
      returnedAmountCents: 60000,
      lentAtMillis: lentAt,
      dueBackAtMillis: dueBackAt,
      status: "returned",
      returnedAtMillis: Date.now() - 1000,
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/lentRecords`).doc("lent_1").delete()
  );
});

test("Shift Cash Reconciliation: expenses, cashLogs, summary fields, bounds, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);
  const startMs = Date.now() - 3600000;

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_cash_1").set({
      userId: ALICE_UID,
      platform: "Foodi",
      startedAtMillis: startMs,
      status: "active",
      notes: "Night shift",
      openingCashCents: 50000,
      codCollectedCents: 0,
      instantCashCents: 0,
      codDepositedCents: 0,
      totalExpensesCents: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid expense subcollection entry
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/expenses`).doc("exp_1").set({
      userId: ALICE_UID,
      shiftId: "shift_cash_1",
      category: "Tea",
      amountCents: 2000,
      note: "Tong stall break",
      occurredAtMillis: Date.now() - 1800000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid COD deposit via bKash
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/cashLogs`).doc("log_1").set({
      userId: ALICE_UID,
      shiftId: "shift_cash_1",
      type: "cod_deposit",
      channel: "bKash",
      amountCents: 100000,
      note: "Paid Foodi COD",
      occurredAtMillis: Date.now() - 900000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update shift end-of-shift receipt summary
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_cash_1").update({
      status: "completed",
      endedAtMillis: Date.now() - 1000,
      totalExpensesCents: 2000,
      codCollectedCents: 150000,
      codDepositedCents: 100000,
      actualCashInHandCents: 98000,
      netTakeHomeProfitCents: 45000,
      cashVarianceCents: 0,
      cashVarianceStatus: "balanced",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user & unauthenticated access to expenses / cashLogs
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/expenses`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/expenses`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/cashLogs`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/expenses`).doc("exp_1").delete());

  // Reject negative/zero amount, invalid type, invalid status, and mismatched shiftId
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/expenses`).doc("exp_bad").set({
      userId: ALICE_UID,
      shiftId: "shift_cash_1",
      category: "Tea",
      amountCents: 0,
      note: "",
      occurredAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/expenses`).doc("exp_mismatch").set({
      userId: ALICE_UID,
      shiftId: "other_shift",
      category: "Tea",
      amountCents: 2000,
      note: "",
      occurredAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/cashLogs`).doc("log_bad_type").set({
      userId: ALICE_UID,
      shiftId: "shift_cash_1",
      type: "unknown_type",
      channel: "bKash",
      amountCents: 5000,
      note: "",
      occurredAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/shifts`).doc("shift_cash_1").update({
      cashVarianceStatus: "bogus",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Clean deletes succeed for owner
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/expenses`).doc("exp_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shifts/shift_cash_1/cashLogs`).doc("log_1").delete()
  );
});


