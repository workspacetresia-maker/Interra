const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_intera_123";
const BOB_UID = "bob_intera_456";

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

test("Unauthenticated user cannot read or write materials", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const col = unauthDb.collection("users").doc(ALICE_UID).collection("materials");
  const now = new Date(Date.now() - 1000);

  await assertFails(col.get());
  await assertFails(
    col.doc("mat_1").set({
      userId: ALICE_UID,
      name: "Kaca 5 mm",
      category: "TANK",
      purchasePrice: 250000,
      purchaseQuantity: 1,
      unitCode: "m2",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated owner: valid Kotlin create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("materials");
  const created = new Date(Date.now() - 10000);

  // Empty subcollection list must succeed
  await assertSucceeds(col.get());

  // Mirror MaterialRepository.addMaterial payload (standard unit, no @DocumentId id key)
  await assertSucceeds(
    col.doc("mat_soil_1").set({
      userId: ALICE_UID,
      name: "Soil Mix Premium",
      category: "MEDIA",
      purchasePrice: 35000,
      purchaseQuantity: 1,
      unitCode: "kg",
      notes: "Campuran cocopeat dan humus",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Custom unit material create
  await assertSucceeds(
    col.doc("mat_custom_1").set({
      userId: ALICE_UID,
      name: "Fittonia Pot Mini",
      category: "TANAMAN",
      purchasePrice: 60000,
      purchaseQuantity: 10,
      unitCode: "custom",
      customUnitName: "pot",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mirror MaterialRepository.updateMaterial partial update payload
  await assertSucceeds(
    col.doc("mat_soil_1").update({
      name: "Soil Mix Premium v2",
      category: "MEDIA",
      purchasePrice: 38000,
      purchaseQuantity: 1,
      unitCode: "kg",
      customUnitName: "",
      notes: "Harga terbaru",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List & get succeed for owner
  await assertSucceeds(col.get());
  await assertSucceeds(col.doc("mat_soil_1").get());

  // Delete succeeds for owner
  await assertSucceeds(col.doc("mat_custom_1").delete());
});

test("Validation bounds: rejects ghost fields, id field, future timestamp, invalid custom unit, immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("materials");
  const past = new Date(Date.now() - 10000);
  const future = new Date(Date.now() + 60000);

  // Reject @DocumentId 'id' in payload
  await assertFails(
    col.doc("mat_bad_id").set({
      id: "mat_bad_id",
      userId: ALICE_UID,
      name: "Kaca",
      category: "TANK",
      purchasePrice: 200000,
      purchaseQuantity: 1,
      unitCode: "m2",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    col.doc("mat_ghost").set({
      userId: ALICE_UID,
      name: "Kaca",
      category: "TANK",
      purchasePrice: 200000,
      purchaseQuantity: 1,
      unitCode: "m2",
      isAdmin: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject custom unit without customUnitName
  await assertFails(
    col.doc("mat_bad_custom").set({
      userId: ALICE_UID,
      name: "Lumut Ikat",
      category: "TANAMAN",
      purchasePrice: 20000,
      purchaseQuantity: 5,
      unitCode: "custom",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp
  await assertFails(
    col.doc("mat_future").set({
      userId: ALICE_UID,
      name: "Lem Silikon",
      category: "TANK",
      purchasePrice: 50000,
      purchaseQuantity: 300,
      unitCode: "ml",
      createdAt: future,
      updatedAt: future,
    })
  );

  // Seed valid doc then reject immutable createdAt mutation on update
  await assertSucceeds(
    col.doc("mat_immut").set({
      userId: ALICE_UID,
      name: "Lem Silikon",
      category: "TANK",
      purchasePrice: 50000,
      purchaseQuantity: 300,
      unitCode: "ml",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    col.doc("mat_immut").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, update, or delete Alice's materials", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("materials")
      .doc("alice_mat")
      .set({
        userId: ALICE_UID,
        name: "Pasir Silika",
        category: "MEDIA",
        purchasePrice: 18000,
        purchaseQuantity: 1,
        unitCode: "kg",
        createdAt: past,
        updatedAt: past,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceColAsBob = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("materials");

  await assertFails(aliceColAsBob.get());
  await assertFails(aliceColAsBob.doc("alice_mat").get());
  await assertFails(
    aliceColAsBob.doc("alice_mat").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceColAsBob.doc("alice_mat").delete());
});
