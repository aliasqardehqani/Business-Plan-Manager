const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_other_2";
const BIZ_ID = "biz_emerald_1";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

async function seedAliceBusiness() {
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .set({
        ownerId: ALICE_UID,
        name: "فروشگاه زمرد",
        industry: "فروشگاهی",
        currency: "تومان",
        role: "OWNER",
        createdAt: ts,
        updatedAt: ts,
      });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedAliceBusiness();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("businesses").get()
  );
  await assertFails(
    unauth
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("products")
      .doc("prod_1")
      .set({
        businessId: BIZ_ID,
        ownerId: ALICE_UID,
        name: "تست",
        priceText: "100000",
        stockQuantity: 10,
        lowStockThreshold: 3,
        active: true,
        createdAt: pastDate(),
        updatedAt: pastDate(),
      })
  );
});

test("User profile creation, partial update, and shadow-field rejection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(8000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "علی‌اصغر",
      email: "owner@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update activeBusinessId
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      activeBusinessId: BIZ_ID,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field (Shadow Update Test)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject cross-user read/write
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Business creation enforces OWNER role, immutability, and rejects future timestamps", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(8000);

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .set({
        ownerId: ALICE_UID,
        name: "بوتیک زمرد",
        industry: "پوشاک",
        phone: "09120000000",
        currency: "تومان",
        description: "فروشگاه تخصصی",
        role: "OWNER",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // List businesses succeeds for owner
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("businesses").get()
  );

  // Partial update allowed fields
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .update({
        name: "بوتیک زمرد پلاس",
        updatedAt: pastDate(1000),
      })
  );

  // Reject future timestamp
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_future")
      .set({
        ownerId: ALICE_UID,
        name: "کسب‌وکار آینده",
        industry: "خدمات",
        currency: "تومان",
        role: "OWNER",
        createdAt: new Date(Date.now() + 120000),
        updatedAt: new Date(Date.now() + 120000),
      })
  );

  // Reject role tampering on update
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .update({
        role: "MANAGER",
        updatedAt: pastDate(500),
      })
  );
});

test("Products & Customers require existing parent business, decimal priceText, and reject cross-tenant access", async () => {
  await seedAliceBusiness();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Valid product create (no @DocumentId `id` key)
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("products")
      .doc("prod_1")
      .set({
        businessId: BIZ_ID,
        ownerId: ALICE_UID,
        name: "قهوه عربیکا",
        sku: "COF-101",
        category: "نوشیدنی",
        priceText: "450000",
        stockQuantity: 12,
        lowStockThreshold: 5,
        active: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Reject orphaned product under non-existent business
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("non_existent_biz")
      .collection("products")
      .doc("prod_orphan")
      .set({
        businessId: "non_existent_biz",
        ownerId: ALICE_UID,
        name: "محصول یتیم",
        priceText: "10000",
        stockQuantity: 1,
        lowStockThreshold: 1,
        active: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Reject invalid priceText (non-decimal)
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("products")
      .doc("prod_bad_price")
      .set({
        businessId: BIZ_ID,
        ownerId: ALICE_UID,
        name: "قیمت خراب",
        priceText: "free",
        stockQuantity: 2,
        lowStockThreshold: 1,
        active: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Valid customer create + partial update
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("customers")
      .doc("cust_1")
      .set({
        businessId: BIZ_ID,
        ownerId: ALICE_UID,
        fullName: "سارا محمدی",
        phone: "09123456789",
        segment: "VIP",
        totalSpentText: "3200000",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("customers")
      .doc("cust_1")
      .update({
        notes: "مشتری وفادار",
        updatedAt: pastDate(1000),
      })
  );

  // Cross-tenant read denied for Bob
  await assertFails(
    bob
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("customers")
      .get()
  );
});

test("SMS Campaigns enforce DRAFT creation, dispatch transition, and terminal SENT lock", async () => {
  await seedAliceBusiness();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(6000);
  const campRef = alice
    .collection("users")
    .doc(ALICE_UID)
    .collection("businesses")
    .doc(BIZ_ID)
    .collection("sms_campaigns")
    .doc("camp_1");

  // Cannot create directly as SENT
  await assertFails(
    campRef.set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      title: "کمپین تخفیف",
      messageBody: "۲۰ درصد تخفیف ویژه",
      providerName: "MockSmsProvider",
      status: "SENT",
      recipientCount: 2,
      recipientPreview: ["سارا محمدی", "رضا کریمی"],
      estimatedCostText: "500",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create as DRAFT succeeds
  await assertSucceeds(
    campRef.set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      title: "کمپین تخفیف",
      messageBody: "۲۰ درصد تخفیف ویژه",
      providerName: "MockSmsProvider",
      status: "DRAFT",
      recipientCount: 2,
      recipientPreview: ["سارا محمدی", "رضا کریمی"],
      estimatedCostText: "500",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Dispatch DRAFT -> SENT succeeds
  await assertSucceeds(
    campRef.update({
      status: "SENT",
      deliverySummary: "ارسال شبیه‌سازی‌شده موفق به ۲ گیرنده",
      providerName: "MockSmsProvider",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: SENT campaign cannot be updated or deleted
  await assertFails(
    campRef.update({
      title: "ویرایش پس از ارسال",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(campRef.delete());
});

test("Conversations, Messages, Content, AI Usage Logs, and Activity Logs enforce append-only auditability", async () => {
  await seedAliceBusiness();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(6000);
  const bizRef = alice
    .collection("users")
    .doc(ALICE_UID)
    .collection("businesses")
    .doc(BIZ_ID);

  await assertSucceeds(
    bizRef.collection("conversations").doc("conv_1").set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      title: "تحلیل موجودی انبار",
      lastMessagePreview: "کدام محصولات کم‌موجود هستند؟",
      messageCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bizRef
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        businessId: BIZ_ID,
        conversationId: "conv_1",
        ownerId: ALICE_UID,
        role: "USER",
        content: "کدام محصولات کم‌موجود هستند؟",
        createdAt: ts,
      })
  );

  // Messages are append-only (no update)
  await assertFails(
    bizRef
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .update({ content: "ویرایش غیرمجاز" })
  );

  // AI usage log & activity log are immutable
  await assertSucceeds(
    bizRef.collection("ai_usage_logs").doc("ai_1").set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      feature: "ASSISTANT_CHAT",
      modelName: "gemini-3.8-flash",
      estimatedTokens: 320,
      createdAt: ts,
    })
  );
  await assertFails(
    bizRef.collection("ai_usage_logs").doc("ai_1").delete()
  );

  await assertSucceeds(
    bizRef.collection("activity_logs").doc("act_1").set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      actionType: "PRODUCT_CREATED",
      summary: "محصول قهوه عربیکا افزوده شد",
      createdAt: ts,
    })
  );
  await assertFails(
    bizRef.collection("activity_logs").doc("act_1").update({ summary: "تقلب" })
  );
});
