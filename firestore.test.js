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
const ADMIN_UID = "admin_uid_999";
const ADMIN_EMAIL = "thenoumiii90@gmail.com";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("recharges").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("network_configs").get());
  await assertFails(unauthDb.collection("support_tickets").get());
});

test("User profile creation, update, and privilege escalation prevention", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  // Valid initial profile creation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Khan",
      email: "alice@example.com",
      role: "USER",
      status: "ACTIVE",
      walletBalancePkr: 0,
      customCommissionBonus: 0,
      preferredLanguage: "EN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot self-assign ADMIN role or free wallet balance on create
  await assertFails(
    aliceDb.collection("users").doc("evil_profile").set({
      userId: ALICE_UID,
      displayName: "Alice Khan",
      email: "alice@example.com",
      role: "ADMIN",
      status: "ACTIVE",
      walletBalancePkr: 5000,
      customCommissionBonus: 0,
      preferredLanguage: "EN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid language & phone update by owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "UR",
      phoneNumber: "03001234567",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner cannot inflate own walletBalancePkr or escalate role
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalancePkr: 10000,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Non-admin cannot list all users
  await assertFails(aliceDb.collection("users").get());
});

test("Email spoofing attack with unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collection("recharges").get());
});

test("Recharge transactions: owner create, scoped list, cross-user denial, and immutable receipt fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  const validPayload = {
    userId: ALICE_UID,
    userEmail: "alice@example.com",
    transactionId: "PKL-20261202-100001",
    mobileNumber: "03001234567",
    detectedNetwork: "JAZZ",
    selectedNetwork: "JAZZ",
    portedNumber: false,
    amountPkr: 500,
    commissionPkr: 12.5,
    netPayablePkr: 500,
    paymentMethod: "EASYPAISA",
    paymentAccount: "03001234567",
    gatewayRefId: "EP-981231",
    status: "SUCCESS",
    paymentStatus: "VERIFIED",
    otpVerified: true,
    environment: "SANDBOX_TEST",
    createdAt: now,
    updatedAt: now,
  };

  // Valid create by Alice
  await assertSucceeds(aliceDb.collection("recharges").doc("tx_alice_1").set(validPayload));

  // Reject unverified OTP
  await assertFails(
    aliceDb.collection("recharges").doc("tx_alice_no_otp").set({
      ...validPayload,
      otpVerified: false,
    })
  );

  // Reject @DocumentId "id" shadow field
  await assertFails(
    aliceDb.collection("recharges").doc("tx_alice_with_id").set({
      ...validPayload,
      id: "tx_alice_with_id",
    })
  );

  // Reject invalid Pakistani mobile format
  await assertFails(
    aliceDb.collection("recharges").doc("tx_bad_phone").set({
      ...validPayload,
      mobileNumber: "12345",
    })
  );

  // Scoped query for Alice succeeds; unfiltered query fails for non-admin
  await assertSucceeds(aliceDb.collection("recharges").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("recharges").get());

  // Cross-user read & update denied
  await assertFails(bobDb.collection("recharges").doc("tx_alice_1").get());
  await assertFails(
    bobDb.collection("recharges").doc("tx_alice_1").update({
      status: "REFUNDED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Alice cannot alter her own completed receipt
  await assertFails(
    aliceDb.collection("recharges").doc("tx_alice_1").update({
      amountPkr: 5000,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Admin capabilities: list all users/recharges, update network commission, resolve support ticket", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  // Admin can configure SIM network commission
  await assertSucceeds(
    adminDb.collection("network_configs").doc("jazz").set({
      networkCode: "JAZZ",
      displayName: "Jazz",
      commissionPercent: 3.0,
      minAmount: 50,
      maxAmount: 50000,
      active: true,
      updatedAt: now,
    })
  );

  // Non-admin can read network_configs, cannot modify
  await assertSucceeds(aliceDb.collection("network_configs").get());
  await assertFails(
    aliceDb.collection("network_configs").doc("jazz").update({
      commissionPercent: 15.0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Alice creates support ticket
  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("ticket_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      subject: "Pending load check",
      message: "Please verify transaction PKL-20261202-100001",
      relatedTransactionId: "PKL-20261202-100001",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin lists all tickets and resolves ticket_1
  await assertSucceeds(adminDb.collection("support_tickets").get());
  await assertSucceeds(
    adminDb.collection("support_tickets").doc("ticket_1").update({
      status: "RESOLVED",
      adminReply: "Verified with Jazz distributor. Balance credited.",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Admin can list all users and all recharges
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("recharges").get());
});
