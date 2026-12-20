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

test("Unauthenticated users are denied read and write across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("repair_orders").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("repair_orders").doc("ord-1").set({
      userId: ALICE_UID,
      orderNumber: "FF-001",
      customerName: "Test",
      deviceCategory: "PHONE",
      deviceManufacturer: "Apple",
      deviceModel: "iPhone 15",
      reportedProblem: "No power",
      status: "RECEIVED",
      warrantyDays: 30,
      totalAmountCents: 1000,
      amountPaidCents: 0,
      remainingBalanceCents: 1000,
      currencyCode: "USD",
      passportCode: "FFP-001-ABCD",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, and list workshop account, orders, customers, inventory, and passports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Owner",
      email: "alice@fixflow.test",
      workshopName: "Alice Electronics",
      ordersSyncedCount: 1,
      customersSyncedCount: 1,
      partsSyncedCount: 1,
      passportsSyncedCount: 1,
      lastSyncAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust-1").set({
      userId: ALICE_UID,
      fullName: "Tariq Hassan",
      phoneNumber: "+201001234567",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("repair_orders").doc("ord-1").set({
      userId: ALICE_UID,
      orderNumber: "FF-2026-0001",
      customerName: "Tariq Hassan",
      deviceCategory: "PHONE",
      deviceManufacturer: "Apple",
      deviceModel: "iPhone 14 Pro",
      serialOrImei: "IMEI-1234",
      reportedProblem: "Screen cracked",
      status: "IN_PROGRESS",
      warrantyDays: 30,
      totalAmountCents: 12000,
      amountPaidCents: 5000,
      remainingBalanceCents: 7000,
      currencyCode: "USD",
      passportCode: "FFP-FF20260001-9A1B",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("repair_orders").doc("ord-1").update({
      status: "DELIVERED",
      amountPaidCents: 12000,
      remainingBalanceCents: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("part-1").set({
      userId: ALICE_UID,
      partName: "OLED Screen",
      category: "Screens",
      sku: "SCR-14P",
      quantityAvailable: 4,
      minStockThreshold: 2,
      sellingPriceCents: 9500,
      supplierName: "Cairo Parts",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("repair_passports").doc("pass-1").set({
      userId: ALICE_UID,
      orderId: "ord-1",
      orderNumber: "FF-2026-0001",
      passportCode: "FFP-FF20260001-9A1B",
      workshopName: "Alice Electronics",
      deviceSummary: "Apple iPhone 14 Pro",
      status: "DELIVERED",
      warrantyDays: 30,
      warrantySummary: "30 days active warranty",
      totalAmountCents: 12000,
      amountPaidCents: 12000,
      currencyCode: "USD",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("repair_orders").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("repair_passports").get());
});

test("Cross-user isolation, shadow fields, future timestamps, @DocumentId 'id', and cancelled locks fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("repair_orders").doc("ord-cancel").set({
      userId: ALICE_UID,
      orderNumber: "FF-999",
      customerName: "Client A",
      deviceCategory: "LAPTOP",
      deviceManufacturer: "Dell",
      deviceModel: "XPS 13",
      reportedProblem: "No boot",
      status: "CANCELLED",
      warrantyDays: 0,
      totalAmountCents: 0,
      amountPaidCents: 0,
      remainingBalanceCents: 0,
      currencyCode: "USD",
      passportCode: "FFP-999-CCCC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read/list/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("repair_orders").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("repair_orders").doc("ord-cancel").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customers").doc("hijack").set({
      userId: BOB_UID,
      fullName: "Attacker",
      phoneNumber: "000",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Shadow field / @DocumentId 'id' key rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust-bad").set({
      id: "cust-bad",
      userId: ALICE_UID,
      fullName: "Ghost Key",
      phoneNumber: "123",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust-future").set({
      userId: ALICE_UID,
      fullName: "Future",
      phoneNumber: "123",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Terminal CANCELLED order cannot be updated
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("repair_orders").doc("ord-cancel").update({
      status: "DELIVERED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
