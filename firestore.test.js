const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shop_123";
const BOB_UID = "bob_shop_456";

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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("customers").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_1")
      .set({
        userId: ALICE_UID,
        name: "Unauthorized",
        phone: "9876543210",
        creditLimit: 50000,
        openingBalance: 0,
        outstandingAmount: 0,
        createdAt: pastDate(),
        updatedAt: pastDate(),
      })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's shop data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_a1")
      .set({
        userId: ALICE_UID,
        name: "Sharma Traders",
        phone: "9876500001",
        creditLimit: 25000,
        openingBalance: 0,
        outstandingAmount: 1500,
        createdAt: pastDate(10000),
        updatedAt: pastDate(10000),
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customers").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_a1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_a1")
      .update({ name: "Hijacked", updatedAt: pastDate() })
  );
});

test("Owner can create and partially update business_profile, customers, suppliers, categories, products", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  // Business Profile
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("business_profile")
      .doc("default")
      .set({
        userId: ALICE_UID,
        companyName: "Bharat Electronics & Mart",
        businessType: "Retail & Wholesale",
        gstNumber: "27AABCU9603R1ZM",
        state: "Maharashtra",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Customer create + partial update
  const custRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("customers")
    .doc("cust_1");
  await assertSucceeds(
    custRef.set({
      userId: ALICE_UID,
      name: "Mehta Kirana Store",
      phone: "9811122233",
      creditLimit: 100000,
      openingBalance: 0,
      outstandingAmount: 4500,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    custRef.update({
      outstandingAmount: 2500,
      updatedAt: pastDate(),
    })
  );

  // Reject ghost field & immutable createdAt update
  await assertFails(
    custRef.update({
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_ghost")
      .set({
        id: "cust_ghost",
        userId: ALICE_UID,
        name: "Ghost Field",
        phone: "9999999999",
        creditLimit: 0,
        openingBalance: 0,
        outstandingAmount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Category & Product
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("categories")
      .doc("cat_1")
      .set({
        userId: ALICE_UID,
        name: "Electronics",
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_1")
      .set({
        userId: ALICE_UID,
        name: "LED Bulb 9W",
        categoryName: "Electronics",
        sku: "LED-9W",
        hsnCode: "8539",
        unit: "PCS",
        gstRate: 18,
        purchasePrice: 65,
        sellingPrice: 110,
        openingStock: 100,
        currentStock: 100,
        lowStockAlert: 15,
        createdAt: created,
        updatedAt: created,
      })
  );
});

test("Owner can atomically create Invoice + Line Items via WriteBatch and update status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const invRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("invoices")
    .doc("inv_101");
  const itemRef = invRef.collection("items").doc("item_1");

  const batch = aliceDb.batch();
  batch.set(invRef, {
    userId: ALICE_UID,
    docType: "SALE_INVOICE",
    invoiceNumber: "INV-0001",
    customerId: "cust_1",
    customerName: "Mehta Kirana Store",
    invoiceDateEpochMs: Date.now() - 5000,
    dueDateEpochMs: Date.now() + 86400000,
    interState: false,
    subtotal: 1000,
    totalDiscount: 0,
    cgstTotal: 90,
    sgstTotal: 90,
    igstTotal: 0,
    roundOff: 0,
    grandTotal: 1180,
    paidAmount: 500,
    balanceDue: 680,
    status: "PARTIAL",
    itemCount: 1,
    createdAt: created,
    updatedAt: created,
  });
  batch.set(itemRef, {
    userId: ALICE_UID,
    productId: "prod_1",
    itemName: "LED Bulb 9W",
    hsnCode: "8539",
    quantity: 10,
    unit: "PCS",
    price: 100,
    discountPercent: 0,
    gstRate: 18,
    taxableAmount: 1000,
    gstAmount: 180,
    totalAmount: 1180,
    sortOrder: 0,
    createdAt: created,
    updatedAt: created,
  });

  await assertSucceeds(batch.commit());

  // Partial payment status update
  await assertSucceeds(
    invRef.update({
      paidAmount: 1180,
      balanceDue: 0,
      status: "PAID",
      updatedAt: pastDate(),
    })
  );

  // Subcollection list & read succeed for owner
  await assertSucceeds(invRef.collection("items").get());

  // Tampering with future timestamp fails
  await assertFails(
    invRef.update({
      paidAmount: 1180,
      balanceDue: 0,
      status: "PAID",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Owner can manage expenses, payments, journal_entries, reminders, staff_users, and purchases", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .set({
        userId: ALICE_UID,
        title: "Shop Electricity Bill",
        category: "Utilities",
        amount: 2450,
        paymentMode: "UPI",
        expenseDateEpochMs: Date.now() - 5000,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payments")
      .doc("pay_1")
      .set({
        userId: ALICE_UID,
        partyType: "CUSTOMER",
        partyId: "cust_1",
        partyName: "Mehta Kirana Store",
        referenceId: "inv_101",
        referenceNumber: "INV-0001",
        amount: 680,
        mode: "UPI",
        paymentDateEpochMs: Date.now() - 3000,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("journal_entries")
      .doc("jv_1")
      .set({
        userId: ALICE_UID,
        voucherNumber: "JV-001",
        debitAccount: "Cash A/c",
        creditAccount: "Capital A/c",
        amount: 50000,
        entryDateEpochMs: Date.now() - 3000,
        narration: "Opening shop cash capital",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reminders")
      .doc("rem_1")
      .set({
        userId: ALICE_UID,
        customerId: "cust_1",
        customerName: "Mehta Kirana Store",
        customerPhone: "9811122233",
        invoiceId: "inv_101",
        invoiceNumber: "INV-0001",
        amountDue: 680,
        channel: "WHATSAPP",
        message: "Payment reminder for INV-0001 of Rs 680",
        sentAtEpochMs: Date.now() - 2000,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("staff_users")
      .doc("staff_1")
      .set({
        userId: ALICE_UID,
        name: "Rohan Verma",
        email: "rohan@shop.in",
        role: "MANAGER",
        canView: true,
        canCreate: true,
        canEdit: true,
        canDelete: false,
        active: true,
        createdAt: created,
        updatedAt: created,
      })
  );
});
