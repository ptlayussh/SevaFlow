const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_donor_1";
const BOB_UID = "bob_donor_2";
const ADMIN_UID = "admin_ayush_1";
const ADMIN_EMAIL = "patelayush0010@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, name, email, ts) {
  return {
    userId: uid,
    fullName: name,
    email: email,
    phone: "+1-555-0101",
    city: "San Francisco",
    country: "United States",
    preferredCause: "Clean Water",
    totalDonatedCents: 0,
    donationCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDonationPayload(uid, name, email, ts) {
  return {
    userId: uid,
    donorName: name,
    donorEmail: email,
    causeId: "clean_water",
    causeTitle: "Clean Water Initiative",
    receiverName: "AquaWell Relief Trust",
    amountCents: 50000,
    currency: "INR",
    paymentMethodBrand: "UPI",
    cardLast4: "yush",
    gatewayProvider: "HeartShield AES-256 Vault",
    gatewayTransactionId: "hs_tx_987654321",
    encryptionAlgorithm: "AES-256-GCM",
    encryptedPayloadCiphertext: "QmFzZTY0RW5jcnlwdGVkUGF5bG9hZERhdGE=",
    encryptionIv: "MTJCWTFJVkRBVEE=",
    payloadSha256: "a".repeat(64),
    paymentStatus: "COMPLETED",
    dedicationNote: "Keep going!",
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

test("Unauthenticated user cannot read or write profiles or donations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("donations").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, "Alice", "alice@example.com", ts))
  );
  await assertFails(
    unauthDb.collection("donations").doc("don_unauth").set(validDonationPayload(ALICE_UID, "Alice", "alice@example.com", ts))
  );
});

test("Donor can create own profile, update contact fields, and cannot spoof stats or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, "Alice Doe", "alice@example.com", created))
  );

  // Valid partial profile update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      city: "Seattle",
      phone: "+1-555-9999",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject arbitrary stats inflation during profile edit
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Alice",
      totalDonatedCents: 999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Donor can atomically submit encrypted donation and query own history; immutable afterwards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, "Alice Doe", "alice@example.com", created))
  );

  // Atomic batch: create donation + increment donor totals
  const txTime = new Date(Date.now() - 2000);
  const batch = aliceDb.batch();
  batch.set(
    aliceDb.collection("donations").doc("don_alice_1"),
    validDonationPayload(ALICE_UID, "Alice Doe", "alice@example.com", txTime)
  );
  batch.update(aliceDb.collection("users").doc(ALICE_UID), {
    totalDonatedCents: 50000,
    donationCount: 1,
    updatedAt: txTime,
  });
  await assertSucceeds(batch.commit());

  // Reject unsupported currency code
  await assertFails(
    aliceDb.collection("donations").doc("don_alice_eur").set({
      ...validDonationPayload(ALICE_UID, "Alice Doe", "alice@example.com", txTime),
      currency: "EUR",
    })
  );

  // Filtered query succeeds
  await assertSucceeds(
    aliceDb.collection("donations").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered query on donations rejected for non-admin
  await assertFails(aliceDb.collection("donations").get());

  // Reject @DocumentId 'id' leakage
  await assertFails(
    aliceDb.collection("donations").doc("don_alice_bad").set({
      id: "don_alice_bad",
      ...validDonationPayload(ALICE_UID, "Alice Doe", "alice@example.com", txTime),
    })
  );

  // Immutable ledger: update and delete must fail
  await assertFails(
    aliceDb.collection("donations").doc("don_alice_1").update({ amountCents: 100 })
  );
  await assertFails(
    aliceDb.collection("donations").doc("don_alice_1").delete()
  );
});

test("Cross-user isolation blocks Bob from reading Alice's profile or donations", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, "Alice Doe", "alice@example.com", created));
    await db.collection("donations").doc("don_alice_1").set(validDonationPayload(ALICE_UID, "Alice Doe", "alice@example.com", created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("donations").doc("don_alice_1").get());
  await assertFails(bobDb.collection("donations").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("donations").get());
});

test("Authorized admin (verified patelayush0010@gmail.com) can list and read ALL donor profiles and donations; spoofed unverified email is denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, "Alice Doe", "alice@example.com", created));
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, "Bob Roe", "bob@example.com", created));
    await db.collection("donations").doc("don_alice_1").set(validDonationPayload(ALICE_UID, "Alice Doe", "alice@example.com", created));
    await db.collection("donations").doc("don_bob_1").set(validDonationPayload(BOB_UID, "Bob Roe", "bob@example.com", created));
  });

  // Spoofed unverified admin email MUST fail
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collection("donations").get());
  await assertFails(spoofDb.collection("users").doc(ALICE_UID).get());

  // Verified admin succeeds in viewing all records
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("donations").get());
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(adminDb.collection("donations").doc("don_bob_1").get());

  // Even if an /admins doc exists for another email, only patelayush0010@gmail.com is admin
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(BOB_UID).set({ active: true });
  });
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("donations").doc("don_alice_1").get());

  // Admin cannot self-promote in /admins
  await assertFails(adminDb.collection("admins").doc("spoof_uid").set({ active: true }));
});
