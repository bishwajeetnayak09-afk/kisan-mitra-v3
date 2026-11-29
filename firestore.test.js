const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const FARMER_UID = "farmer_ramesh_01";
const BUYER_UID = "buyer_anita_02";
const OTHER_UID = "outsider_vikram_03";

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

function validTimestamp() {
  return new Date(Date.now() - 2000);
}

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(FARMER_UID).get());
  await assertFails(unauthDb.collection("listings").where("status", "==", "active").get());
  await assertFails(unauthDb.collection("buyer_demands").where("status", "==", "open").get());
  await assertFails(
    unauthDb.collection("orders").where("participantIds", "array-contains", FARMER_UID).get()
  );
  await assertFails(
    unauthDb.collection("listings").doc("listing_1").set({
      farmerId: FARMER_UID,
      farmerName: "Ramesh",
      cropName: "Wheat",
      category: "Grains",
      variety: "Sharbati",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      mandiHub: "Sehore APMC",
      pricePerKg: 30,
      availableKg: 500,
      minOrderKg: 50,
      qualityGrade: "Grade A",
      harvestWindow: "Freshly Harvested",
      organic: true,
      status: "active",
      createdAt: validTimestamp(),
      updatedAt: validTimestamp(),
    })
  );
});

test("Users & Saved Schemes: owner isolation and shadow field rejection", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  // Valid profile create (mirrors Kotlin UserRepository)
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).set({
      userId: FARMER_UID,
      displayName: "Ramesh Patel",
      role: "farmer",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      farmOrBusinessName: "Green Valley Farm",
      primaryCrops: "Wheat, Soybean",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial profile update succeeds
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).update({
      district: "Bhopal",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user PII read/write rejected
  await assertFails(otherDb.collection("users").doc(FARMER_UID).get());
  await assertFails(
    otherDb.collection("users").doc(FARMER_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field rejected
  await assertFails(
    farmerDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      displayName: "Spoof",
      role: "farmer",
      stateRegion: "Punjab",
      district: "Ludhiana",
      farmOrBusinessName: "Fake Farm",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Saved scheme create/list/delete scoped to userId
  await assertSucceeds(
    farmerDb
      .collection("users")
      .doc(FARMER_UID)
      .collection("saved_schemes")
      .doc("pm_kisan")
      .set({
        schemeId: "pm_kisan",
        title: "PM-KISAN Samman Nidhi",
        category: "Income Support",
        stateRegion: "All India (Central)",
        notes: "Check bank e-KYC",
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).collection("saved_schemes").get()
  );
  await assertFails(
    otherDb.collection("users").doc(FARMER_UID).collection("saved_schemes").get()
  );
});

test("Crop Listings: farmer create/update, active marketplace query, unfiltered query rejected", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const ts = validTimestamp();

  // Valid listing create (NO @DocumentId `id` field)
  await assertSucceeds(
    farmerDb.collection("listings").doc("listing_wheat_1").set({
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      cropName: "Sharbati Wheat",
      category: "Grains",
      variety: "MP Sharbati",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      mandiHub: "Sehore APMC Mandi",
      pricePerKg: 31.5,
      availableKg: 1000,
      minOrderKg: 50,
      qualityGrade: "Grade A",
      harvestWindow: "Ready Now",
      organic: true,
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Paused listing owned by farmer
  await assertSucceeds(
    farmerDb.collection("listings").doc("listing_paused_2").set({
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      cropName: "Desi Chana",
      category: "Pulses",
      variety: "Kabuli",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      mandiHub: "Sehore APMC Mandi",
      pricePerKg: 64.0,
      availableKg: 300,
      minOrderKg: 25,
      qualityGrade: "Grade A",
      harvestWindow: "Next Week",
      organic: false,
      status: "paused",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Buyer can query active listings (matches Kotlin MarketplaceRepository)
  await assertSucceeds(
    buyerDb.collection("listings").where("status", "==", "active").get()
  );

  // Farmer can query own listings (active + paused)
  await assertSucceeds(
    farmerDb.collection("listings").where("farmerId", "==", FARMER_UID).get()
  );

  // Buyer cannot read paused listing or run unfiltered query
  await assertFails(buyerDb.collection("listings").doc("listing_paused_2").get());
  await assertFails(buyerDb.collection("listings").get());

  // Buyer cannot edit farmer's listing
  await assertFails(
    buyerDb.collection("listings").doc("listing_wheat_1").update({
      pricePerKg: 1.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Farmer cannot inject `@DocumentId` id field or future timestamp
  await assertFails(
    farmerDb.collection("listings").doc("listing_bad").set({
      id: "listing_bad",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      cropName: "Tomato",
      category: "Vegetables",
      variety: "Hybrid",
      stateRegion: "Maharashtra",
      district: "Nashik",
      mandiHub: "Lasalgaon APMC",
      pricePerKg: 22.0,
      availableKg: 200,
      minOrderKg: 20,
      qualityGrade: "Grade A",
      harvestWindow: "Today",
      organic: false,
      status: "active",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );
});

test("Buyer Demands: buyer create/update, farmer open query, cross-user write denied", async () => {
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const ts = validTimestamp();

  await assertSucceeds(
    buyerDb.collection("buyer_demands").doc("demand_1").set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      businessName: "FreshHarvest Agro Mart",
      cropName: "Red Onion",
      category: "Vegetables",
      requiredKg: 2000,
      targetPricePerKg: 26.0,
      stateRegion: "Maharashtra",
      mandiHub: "Vashi APMC Navi Mumbai",
      notes: "Need mesh bag packing",
      status: "open",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    farmerDb.collection("buyer_demands").where("status", "==", "open").get()
  );
  await assertFails(farmerDb.collection("buyer_demands").get());
  await assertFails(
    farmerDb.collection("buyer_demands").doc("demand_1").update({
      targetPricePerKg: 100.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Orders & Escrow Lifecycle: participant isolation, referential listing check, terminal lock", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("listings").doc("listing_wheat_1").set({
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      cropName: "Sharbati Wheat",
      category: "Grains",
      variety: "MP Sharbati",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      mandiHub: "Sehore APMC Mandi",
      pricePerKg: 31.5,
      availableKg: 1000,
      minOrderKg: 50,
      qualityGrade: "Grade A",
      harvestWindow: "Ready Now",
      organic: true,
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Orphaned listingId rejected
  await assertFails(
    buyerDb.collection("orders").doc("order_orphan").set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "nonexistent_listing",
      cropName: "Sharbati Wheat",
      quantityKg: 100,
      pricePerKg: 31.5,
      totalAmount: 3150.0,
      paymentMethod: "UPI",
      paymentRefId: "TXN-KM-100001",
      paymentStatus: "escrow_held",
      orderStatus: "confirmed",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid order create
  await assertSucceeds(
    buyerDb.collection("orders").doc("order_1").set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 100,
      pricePerKg: 31.5,
      totalAmount: 3150.0,
      paymentMethod: "UPI",
      paymentRefId: "TXN-KM-100001",
      paymentStatus: "escrow_held",
      orderStatus: "confirmed",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Both participants can query scoped orders; outsider denied
  await assertSucceeds(
    farmerDb.collection("orders").where("participantIds", "array-contains", FARMER_UID).get()
  );
  await assertSucceeds(
    buyerDb.collection("orders").where("participantIds", "array-contains", BUYER_UID).get()
  );
  await assertFails(otherDb.collection("orders").doc("order_1").get());
  await assertFails(otherDb.collection("orders").get());

  // Farmer cannot self-release escrow
  await assertFails(
    farmerDb.collection("orders").doc("order_1").update({
      orderStatus: "delivered",
      paymentStatus: "released",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Farmer dispatches
  await assertSucceeds(
    farmerDb.collection("orders").doc("order_1").update({
      orderStatus: "dispatched",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Buyer confirms delivery and releases escrow
  await assertSucceeds(
    buyerDb.collection("orders").doc("order_1").update({
      orderStatus: "delivered",
      paymentStatus: "released",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Terminal state locked against further edits or deletion
  await assertFails(
    buyerDb.collection("orders").doc("order_1").update({
      orderStatus: "cancelled",
      paymentStatus: "refunded",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(buyerDb.collection("orders").doc("order_1").delete());
});
