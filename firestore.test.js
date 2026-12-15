const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shimbashi_123";
const BOB_UID = "bob_shimbashi_456";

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

test("Unauthenticated user cannot read or write profiles or cleaningLogs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("cleaningLogs").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("log_1")
      .set({
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "ダイ",
        roomCount: 1,
        dateKey: "2026-12-15",
        monthKey: "2026-12",
        loggedTimeText: "10:15:00",
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Authenticated owner can create and update their UserProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      cleanerName: "マフムド",
      hotelName: "the b shimbashi tokyo",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cleanerName: "マフムド",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner can create, update, list, and delete cleaningLogs with valid Japanese cleaning types", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create ダイ log without optional roomNumber/notes
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("log_dai_1")
      .set({
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "ダイ",
        roomCount: 3,
        dateKey: "2026-12-15",
        monthKey: "2026-12",
        loggedTimeText: "09:30:12",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Create ション and 簡易 logs with optional roomNumber and notes
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("log_shon_1")
      .set({
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "ション",
        roomCount: 1,
        roomNumber: "508",
        dateKey: "2026-12-15",
        monthKey: "2026-12",
        loggedTimeText: "10:45:00",
        notes: "Linen extra",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("log_kani_1")
      .set({
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "簡易",
        roomCount: 2,
        dateKey: "2026-12-15",
        monthKey: "2026-12",
        loggedTimeText: "11:20:05",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Edit cleaningType (e.g. ダイ -> ション) and roomCount
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("log_dai_1")
      .update({
        cleaningType: "ション",
        roomCount: 4,
        roomNumber: "301-304",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // List subcollection matches Kotlin repository observeLogs(userId)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .get()
  );

  // Delete log
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("log_kani_1")
      .delete()
  );
});

test("Reject invalid cleaningType, mismatched monthKey, @DocumentId id field, future timestamp, and oversized roomCount", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Invalid cleaningType
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("bad_type")
      .set({
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "INVALID",
        roomCount: 1,
        dateKey: "2026-12-15",
        monthKey: "2026-12",
        loggedTimeText: "10:00:00",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Mismatched monthKey vs dateKey
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("bad_month")
      .set({
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "ダイ",
        roomCount: 1,
        dateKey: "2026-12-15",
        monthKey: "2026-11",
        loggedTimeText: "10:00:00",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Extra @DocumentId 'id' key forbidden
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("bad_id_field")
      .set({
        id: "bad_id_field",
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "ダイ",
        roomCount: 1,
        dateKey: "2026-12-15",
        monthKey: "2026-12",
        loggedTimeText: "10:00:00",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("bad_time")
      .set({
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "ダイ",
        roomCount: 1,
        dateKey: "2026-12-15",
        monthKey: "2026-12",
        loggedTimeText: "10:00:00",
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Out of bounds roomCount (0 or > 200)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("bad_count")
      .set({
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "ダイ",
        roomCount: 0,
        dateKey: "2026-12-15",
        monthKey: "2026-12",
        loggedTimeText: "10:00:00",
        createdAt: created,
        updatedAt: created,
      })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's profile or cleaningLogs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("alice_log")
      .set({
        userId: ALICE_UID,
        cleanerName: "マフムド",
        hotelName: "the b shimbashi tokyo",
        cleaningType: "ダイ",
        roomCount: 2,
        dateKey: "2026-12-15",
        monthKey: "2026-12",
        loggedTimeText: "09:00:00",
        createdAt: new Date(Date.now() - 10000),
        updatedAt: new Date(Date.now() - 10000),
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cleaningLogs").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("alice_log")
      .update({ cleaningType: "簡易" })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cleaningLogs")
      .doc("alice_log")
      .delete()
  );
});
