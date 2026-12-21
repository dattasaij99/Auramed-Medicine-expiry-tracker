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

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: "Elena Vance",
    email: "elena@example.com",
    notificationsEnabled: true,
    alertDaysPrior: 30,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMedicinePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    name: "Atorvastatin 20mg",
    usage: "Cholesterol management",
    dosage: "1 tablet nightly after dinner",
    expiryDateMillis: Date.UTC(2027, 5, 15),
    tabletsLeft: 30,
    form: "TABLET",
    notes: "Store below 25°C",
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

test("Unauthenticated users cannot read or write profiles or medicines", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("medicines").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("medicines")
      .doc("med_1")
      .set(validMedicinePayload(ALICE_UID))
  );
});

test("Owner can create, read, and update own profile; cannot list users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(docRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(docRef.get());
  await assertFails(aliceDb.collection("users").get());

  await assertSucceeds(
    docRef.update({
      notificationsEnabled: false,
      alertDaysPrior: 14,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject future timestamp
  await assertFails(
    docRef.update({
      alertDaysPrior: 7,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access to profile and medicines is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("medicines")
      .doc("med_bob")
      .set(validMedicinePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("medicines").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("medicines")
      .doc("med_bob")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("medicines")
      .doc("med_bob")
      .update({ tabletsLeft: 0, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("medicines")
      .doc("med_bob")
      .delete()
  );
});

test("Owner can CRUD medicines with Kotlin-aligned payloads and empty list succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const medCol = aliceDb.collection("users").doc(ALICE_UID).collection("medicines");

  // Empty subcollection list must succeed
  await assertSucceeds(medCol.get());

  // Create without optional notes field
  const withoutNotes = validMedicinePayload(ALICE_UID);
  delete withoutNotes.notes;
  await assertSucceeds(medCol.doc("med_1").set(withoutNotes));

  // Create with notes field
  await assertSucceeds(medCol.doc("med_2").set(validMedicinePayload(ALICE_UID)));

  // Quick tablet count update
  await assertSucceeds(
    medCol.doc("med_1").update({
      tabletsLeft: 29,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Full editable update preserving userId & createdAt
  await assertSucceeds(
    medCol.doc("med_2").update({
      name: "Atorvastatin 40mg",
      usage: "Updated cholesterol management",
      dosage: "1 tablet daily at bedtime",
      expiryDateMillis: Date.UTC(2028, 0, 1),
      tabletsLeft: 60,
      form: "CAPSULE",
      notes: "Updated note",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(medCol.get());
  await assertSucceeds(medCol.doc("med_1").delete());
});

test("Invalid medicine payloads, extra @DocumentId field, shadow fields, and bad enums are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const medCol = aliceDb.collection("users").doc(ALICE_UID).collection("medicines");

  // Extra @DocumentId 'id' field rejected
  await assertFails(
    medCol.doc("med_id_trap").set(validMedicinePayload(ALICE_UID, { id: "med_id_trap" }))
  );

  // Shadow field rejected
  await assertFails(
    medCol.doc("med_shadow").set(validMedicinePayload(ALICE_UID, { isAdmin: true }))
  );

  // Invalid enum form rejected
  await assertFails(
    medCol.doc("med_enum").set(validMedicinePayload(ALICE_UID, { form: "PATCH" }))
  );

  // Negative tabletsLeft rejected
  await assertFails(
    medCol.doc("med_neg").set(validMedicinePayload(ALICE_UID, { tabletsLeft: -1 }))
  );

  // Empty name rejected
  await assertFails(
    medCol.doc("med_empty_name").set(validMedicinePayload(ALICE_UID, { name: "" }))
  );

  // Spoofed userId rejected
  await assertFails(
    medCol.doc("med_spoof").set(validMedicinePayload(BOB_UID))
  );

  // Oversized name rejected
  await assertFails(
    medCol.doc("med_big").set(validMedicinePayload(ALICE_UID, { name: "A".repeat(121) }))
  );
});
