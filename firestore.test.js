const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const FARMER_UID = "farmer_ramesh_01";
const BUYER_UID = "buyer_anita_02";
const MINOR_UID = "minor_aarav_04";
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

async function seedUserRole(ctx, uid, role) {
  const ts = validTimestamp();
  await ctx.firestore().collection("users").doc(uid).set({
    userId: uid,
    displayName: role === "farmer" ? "Ramesh Patel" : "Anita Deshmukh",
    role,
    stateRegion: "Madhya Pradesh",
    district: "Sehore",
    farmOrBusinessName: role === "farmer" ? "Green Valley Farm" : "Fresh Traders",
    ageYears: 32,
    isAdultConfirmed: true,
    consentStatus: "self_declared_adult",
    consentPolicyVersion: "DPDP-2025-v2-18Plus",
    createdAt: ts,
    updatedAt: ts,
  });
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

test("18+ Age Gate & Account Erasure: 18+ adults allowed, <18 and guardian flows blocked, owner cleanup allowed", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const minorDb = testEnv.authenticatedContext(MINOR_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  // Valid 18+ adult profile create (self-declared, NO full dobIso stored)
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).set({
      userId: FARMER_UID,
      displayName: "Ramesh Patel",
      role: "farmer",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      farmOrBusinessName: "Green Valley Farm",
      primaryCrops: "Wheat, Soybean",
      ageYears: 38,
      isAdultConfirmed: true,
      consentStatus: "self_declared_adult",
      consentPolicyVersion: "DPDP-2025-v2-18Plus",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Storing full dobIso on user profile MUST FAIL
  await assertFails(
    otherDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      displayName: "Other User",
      role: "buyer",
      stateRegion: "Madhya Pradesh",
      district: "Indore",
      farmOrBusinessName: "Other Traders",
      dobIso: "1990-01-01",
      ageYears: 36,
      isAdultConfirmed: true,
      consentStatus: "self_declared_adult",
      consentPolicyVersion: "DPDP-2025-v2-18Plus",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid 18+ consent record (NO full dobIso stored)
  await assertSucceeds(
    farmerDb
      .collection("users")
      .doc(FARMER_UID)
      .collection("consent_records")
      .doc("consent_adult_1")
      .set({
        userId: FARMER_UID,
        subjectType: "adult",
        ageYearsAtConsent: 38,
        isAdultConfirmed: true,
        verificationMethod: "self_declared_18_plus",
        consentScope: "account_onboarding_and_marketplace",
        policyVersion: "DPDP-2025-v2-18Plus",
        status: "active",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Legacy tracking_preference consent record with fake dobIso MUST FAIL
  await assertFails(
    farmerDb
      .collection("users")
      .doc(FARMER_UID)
      .collection("consent_records")
      .doc("consent_tracking_fake")
      .set({
        userId: FARMER_UID,
        subjectType: "tracking_preference",
        dobIso: "verified_on_profile",
        ageYearsAtConsent: 18,
        isAdultConfirmed: true,
        verificationMethod: "explicit_banner_action",
        consentScope: "analytics=false",
        policyVersion: "DPDP-2025-v2-18Plus",
        status: "withdrawn",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Under-18 (age 17) MUST FAIL even if claiming self_declared_adult
  await assertFails(
    minorDb.collection("users").doc(MINOR_UID).set({
      userId: MINOR_UID,
      displayName: "Aarav Kumar",
      role: "farmer",
      stateRegion: "Punjab",
      district: "Ludhiana",
      farmOrBusinessName: "Family Fields",
      ageYears: 17,
      isAdultConfirmed: true,
      consentStatus: "self_declared_adult",
      consentPolicyVersion: "DPDP-2025-v2-18Plus",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Legacy guardian/minor flow MUST FAIL (no minor accounts allowed)
  await assertFails(
    minorDb.collection("users").doc(MINOR_UID).set({
      userId: MINOR_UID,
      displayName: "Aarav Kumar",
      role: "farmer",
      stateRegion: "Punjab",
      district: "Ludhiana",
      farmOrBusinessName: "Family Fields",
      ageYears: 16,
      isAdultConfirmed: false,
      isMinor: true,
      consentStatus: "parental_verified",
      guardianName: "Suresh Kumar",
      guardianContact: "suresh@example.com",
      consentPolicyVersion: "DPDP-2025-v2-18Plus",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Legacy guardian consent record MUST FAIL
  await assertFails(
    minorDb
      .collection("users")
      .doc(MINOR_UID)
      .collection("consent_records")
      .doc("consent_minor")
      .set({
        userId: MINOR_UID,
        subjectType: "minor_with_parental_consent",
        ageYearsAtConsent: 16,
        isAdultConfirmed: false,
        guardianName: "Suresh Kumar",
        guardianContact: "suresh@example.com",
        verificationMethod: "parental_otp_declaration",
        consentScope: "account_onboarding_and_marketplace",
        policyVersion: "DPDP-2025-v2-18Plus",
        status: "active",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Immutable consent record cannot be forged/mutated via update
  await assertFails(
    farmerDb
      .collection("users")
      .doc(FARMER_UID)
      .collection("consent_records")
      .doc("consent_adult_1")
      .update({ status: "withdrawn" })
  );

  // Partial profile update succeeds without touching DOB/age
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).update({
      district: "Bhopal",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user PII read/write/delete rejected
  await assertFails(otherDb.collection("users").doc(FARMER_UID).get());
  await assertFails(otherDb.collection("users").doc(FARMER_UID).collection("consent_records").get());
  await assertFails(otherDb.collection("users").doc(FARMER_UID).delete());
  await assertFails(
    otherDb.collection("users").doc(FARMER_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Saved scheme create/list/delete scoped to userId + owner deletion cleanup succeeds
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

  // Account deletion cleanup: owner can delete own subcollection docs and profile doc
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).collection("saved_schemes").doc("pm_kisan").delete()
  );
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).collection("consent_records").doc("consent_adult_1").delete()
  );
  await assertSucceeds(farmerDb.collection("users").doc(FARMER_UID).delete());
});

test("Grievance tickets: owner isolation and validation", async () => {
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  // Subscriptions & pre-debit collections are removed and default-denied
  await assertFails(
    buyerDb
      .collection("users")
      .doc(BUYER_UID)
      .collection("subscriptions")
      .doc("pro_mandi_alerts")
      .set({ userId: BUYER_UID })
  );
  await assertFails(
    buyerDb
      .collection("users")
      .doc(BUYER_UID)
      .collection("predebit_notices")
      .doc("notice_1")
      .set({ userId: BUYER_UID })
  );

  // Grievance submission & cross-user isolation + owner delete
  await assertSucceeds(
    buyerDb
      .collection("users")
      .doc(BUYER_UID)
      .collection("grievances")
      .doc("ticket_1")
      .set({
        userId: BUYER_UID,
        category: "Privacy / DPDP",
        subject: "Data export clarification",
        description: "Need clarification on how consent logs are exported.",
        status: "submitted",
        slaTarget: "Manual review",
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(otherDb.collection("users").doc(BUYER_UID).collection("grievances").get());
  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).collection("grievances").doc("ticket_1").delete()
  );
});

test("Crop Listings: farmer create/update/delete, active marketplace query, unfiltered query rejected", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const ts = validTimestamp();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedUserRole(ctx, FARMER_UID, "farmer");
    await seedUserRole(ctx, BUYER_UID, "buyer");
  });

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

  await assertSucceeds(
    buyerDb.collection("listings").where("status", "==", "active").get()
  );
  await assertSucceeds(
    farmerDb.collection("listings").where("farmerId", "==", FARMER_UID).get()
  );
  await assertFails(buyerDb.collection("listings").doc("listing_paused_2").get());
  await assertFails(buyerDb.collection("listings").get());
  await assertFails(
    buyerDb.collection("listings").doc("listing_wheat_1").update({
      pricePerKg: 1.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(buyerDb.collection("listings").doc("listing_wheat_1").delete());
  await assertSucceeds(farmerDb.collection("listings").doc("listing_paused_2").delete());
});

test("Orders: listing validation, no self-buy, atomic stock reduction on accept, low-stock reject, delivery after dispatch", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedUserRole(ctx, FARMER_UID, "farmer");
    await seedUserRole(ctx, BUYER_UID, "buyer");
    await seedUserRole(ctx, OTHER_UID, "buyer");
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
    await ctx.firestore().collection("listings").doc("listing_paused_1").set({
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      cropName: "Desi Chana",
      category: "Pulses",
      variety: "Kabuli",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      mandiHub: "Sehore APMC Mandi",
      pricePerKg: 60.0,
      availableKg: 200,
      minOrderKg: 20,
      qualityGrade: "Grade A",
      harvestWindow: "Ready Now",
      organic: false,
      status: "paused",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // 1. Buyers CANNOT buy their own listing
  await assertFails(
    farmerDb.collection("orders").doc("order_self_buy").set({
      buyerId: FARMER_UID,
      buyerName: "Ramesh Patel",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [FARMER_UID, FARMER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 100,
      pricePerKg: 31.5,
      totalAmount: 3150.0,
      orderStatus: "requested",
      deliveryLocation: "Sehore APMC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Order pricePerKg MUST match listing.pricePerKg (tampered price 10.0 fails even if totalAmount == qty * 10.0)
  await assertFails(
    buyerDb.collection("orders").doc("order_wrong_price").set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 100,
      pricePerKg: 10.0,
      totalAmount: 1000.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Order farmerId MUST match listing.farmerId (spoofed farmerId fails)
  await assertFails(
    buyerDb.collection("orders").doc("order_wrong_farmer").set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: OTHER_UID,
      farmerName: "Vikram",
      participantIds: [BUYER_UID, OTHER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 100,
      pricePerKg: 31.5,
      totalAmount: 3150.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 4. Order quantity MUST be within listing's [minOrderKg, availableKg] limits
  await assertFails(
    buyerDb.collection("orders").doc("order_below_min").set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 10,
      pricePerKg: 31.5,
      totalAmount: 315.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    buyerDb.collection("orders").doc("order_above_max").set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 1500,
      pricePerKg: 31.5,
      totalAmount: 47250.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 5. Order against paused listing MUST FAIL
  await assertFails(
    buyerDb.collection("orders").doc("order_paused").set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_paused_1",
      cropName: "Desi Chana",
      quantityKg: 50,
      pricePerKg: 60.0,
      totalAmount: 3000.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 6. Tampered totalAmount (1.0 instead of 100 * 31.5 = 3150.0) MUST FAIL
  await assertFails(
    buyerDb.collection("orders").doc("order_tampered").set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 100,
      pricePerKg: 31.5,
      totalAmount: 1.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 7. Order with initial status != requested MUST FAIL
  await assertFails(
    buyerDb.collection("orders").doc("order_skip_accept").set({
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
      orderStatus: "accepted",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 8. Valid order request create (order_1 by BUYER_UID: 400 kg, order_excess by OTHER_UID: 700 kg while stock=1000)
  const order1Id = `${BUYER_UID}_listing_wheat_1`;
  const orderExcessId = `${OTHER_UID}_listing_wheat_1`;
  await assertSucceeds(
    buyerDb.collection("orders").doc(order1Id).set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 400,
      pricePerKg: 31.5,
      totalAmount: 12600.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    otherDb.collection("orders").doc(orderExcessId).set({
      buyerId: OTHER_UID,
      buyerName: "Vikram Trader",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [OTHER_UID, FARMER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 700,
      pricePerKg: 31.5,
      totalAmount: 22050.0,
      orderStatus: "requested",
      deliveryLocation: "Pune APMC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    farmerDb.collection("orders").where("participantIds", "array-contains", FARMER_UID).get()
  );
  await assertFails(
    testEnv.authenticatedContext("stranger_99").firestore().collection("orders").doc(order1Id).get()
  );

  // Buyer CANNOT accept their own request; Buyer CANNOT confirm delivery while still 'requested'
  await assertFails(
    buyerDb.collection("orders").doc(order1Id).update({
      orderStatus: "accepted",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    buyerDb.collection("orders").doc(order1Id).update({
      orderStatus: "delivered",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Farmer CANNOT accept WITHOUT reducing listing stock atomically in the same batch/transaction
  await assertFails(
    farmerDb.collection("orders").doc(order1Id).update({
      orderStatus: "accepted",
      updatedAt: new Date(Date.now() - 380),
    })
  );

  // Farmer CANNOT accept with wrong stock reduction (e.g. reducing by 100 instead of 400)
  const wrongBatch = farmerDb.batch();
  wrongBatch.update(farmerDb.collection("listings").doc("listing_wheat_1"), {
    availableKg: 900,
    updatedAt: new Date(Date.now() - 370),
  });
  wrongBatch.update(farmerDb.collection("orders").doc(order1Id), {
    orderStatus: "accepted",
    updatedAt: new Date(Date.now() - 370),
  });
  await assertFails(wrongBatch.commit());

  // Farmer accepts order_1 atomically -> stock drops 1000 -> 600
  const acceptBatch = farmerDb.batch();
  acceptBatch.update(farmerDb.collection("listings").doc("listing_wheat_1"), {
    availableKg: 600,
    status: "active",
    updatedAt: new Date(Date.now() - 350),
  });
  acceptBatch.update(farmerDb.collection("orders").doc(order1Id), {
    orderStatus: "accepted",
    updatedAt: new Date(Date.now() - 350),
  });
  await assertSucceeds(acceptBatch.commit());

  const listingAfterAccept = await farmerDb.collection("listings").doc("listing_wheat_1").get();
  assert.equal(listingAfterAccept.data().availableKg, 600);

  // Now order_excess (700 kg) exceeds remaining stock (600 kg):
  // Farmer CANNOT accept order_excess; farmer MUST reject instead
  const lowStockAcceptBatch = farmerDb.batch();
  lowStockAcceptBatch.update(farmerDb.collection("listings").doc("listing_wheat_1"), {
    availableKg: 0,
    status: "sold_out",
    updatedAt: new Date(Date.now() - 330),
  });
  lowStockAcceptBatch.update(farmerDb.collection("orders").doc(orderExcessId), {
    orderStatus: "accepted",
    updatedAt: new Date(Date.now() - 330),
  });
  await assertFails(lowStockAcceptBatch.commit());

  await assertSucceeds(
    farmerDb.collection("orders").doc(orderExcessId).update({
      orderStatus: "rejected",
      updatedAt: new Date(Date.now() - 325),
    })
  );

  // Farmer CANNOT mark delivered; Buyer CANNOT mark delivered while only 'accepted'
  await assertFails(
    farmerDb.collection("orders").doc(order1Id).update({
      orderStatus: "delivered",
      updatedAt: new Date(Date.now() - 320),
    })
  );
  await assertFails(
    buyerDb.collection("orders").doc(order1Id).update({
      orderStatus: "delivered",
      updatedAt: new Date(Date.now() - 310),
    })
  );

  // Farmer marks order_1 dispatched -> buyer can no longer cancel, buyer confirms delivery
  await assertSucceeds(
    farmerDb.collection("orders").doc(order1Id).update({
      orderStatus: "dispatched",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    buyerDb.collection("orders").doc(order1Id).update({
      orderStatus: "cancelled",
      updatedAt: new Date(Date.now() - 250),
    })
  );
  await assertSucceeds(
    buyerDb.collection("orders").doc(order1Id).update({
      orderStatus: "delivered",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    buyerDb.collection("orders").doc(order1Id).update({
      orderStatus: "cancelled",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Order consuming remaining 600 kg sets listing to sold_out when accepted
  const selloutBuyerUid = "buyer_sellout_05";
  const selloutOrderId = `${selloutBuyerUid}_listing_wheat_1`;
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedUserRole(ctx, selloutBuyerUid, "buyer");
  });
  const selloutBuyerDb = testEnv.authenticatedContext(selloutBuyerUid).firestore();
  await assertSucceeds(
    selloutBuyerDb.collection("orders").doc(selloutOrderId).set({
      buyerId: selloutBuyerUid,
      buyerName: "Kiran Traders",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [selloutBuyerUid, FARMER_UID],
      listingId: "listing_wheat_1",
      cropName: "Sharbati Wheat",
      quantityKg: 600,
      pricePerKg: 31.5,
      totalAmount: 18900.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC, Navi Mumbai",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  const selloutBatch = farmerDb.batch();
  selloutBatch.update(farmerDb.collection("listings").doc("listing_wheat_1"), {
    availableKg: 0,
    status: "sold_out",
    updatedAt: new Date(Date.now() - 90),
  });
  selloutBatch.update(farmerDb.collection("orders").doc(selloutOrderId), {
    orderStatus: "accepted",
    updatedAt: new Date(Date.now() - 90),
  });
  await assertSucceeds(selloutBatch.commit());

  // Orders cannot be deleted directly by client (counterparty history preserved)
  await assertFails(buyerDb.collection("orders").doc(order1Id).delete());
  await assertFails(farmerDb.collection("orders").doc(order1Id).delete());
});

test("Order Cancellation Stock Restoration: accepted restores exact qty once (sold_out -> active), requested keeps stock unchanged, deleted listing handled", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  const baseListing = (overrides) => ({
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
    ...overrides,
  });

  const baseOrder = (id, listingId, qty, status, location = "Vashi APMC, Navi Mumbai") => ({
    buyerId: BUYER_UID,
    buyerName: "Anita Deshmukh",
    farmerId: FARMER_UID,
    farmerName: "Ramesh Patel",
    participantIds: [BUYER_UID, FARMER_UID],
    listingId,
    cropName: "Sharbati Wheat",
    quantityKg: qty,
    pricePerKg: 31.5,
    totalAmount: qty * 31.5,
    orderStatus: status,
    deliveryLocation: location,
    createdAt: ts,
    updatedAt: ts,
  });

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("listings").doc("L_active").set(baseListing({ availableKg: 1000, status: "active" }));
    await db.collection("listings").doc("L_soldout").set(baseListing({ availableKg: 0, status: "sold_out" }));
    await db.collection("listings").doc("L_deleted").set(baseListing({ availableKg: 500, status: "active" }));

    await db.collection("orders").doc("ord_req").set(baseOrder("ord_req", "L_active", 200, "requested"));
    await db.collection("orders").doc("ord_acc_1").set(baseOrder("ord_acc_1", "L_active", 400, "accepted"));
    await db.collection("orders").doc("ord_acc_2").set(baseOrder("ord_acc_2", "L_active", 400, "accepted"));
    await db.collection("orders").doc("ord_soldout").set(baseOrder("ord_soldout", "L_soldout", 300, "accepted"));
    await db.collection("orders").doc("ord_del_listing").set(baseOrder("ord_del_listing", "L_deleted", 150, "accepted"));
  });

  // 1. Cancelling a 'requested' order MUST NOT modify stock
  const reqWithStockBatch = buyerDb.batch();
  reqWithStockBatch.update(buyerDb.collection("listings").doc("L_active"), {
    availableKg: 1200,
    status: "active",
    lastStockOrderId: "ord_req",
    updatedAt: new Date(Date.now() - 400),
  });
  reqWithStockBatch.update(buyerDb.collection("orders").doc("ord_req"), {
    orderStatus: "cancelled",
    updatedAt: new Date(Date.now() - 400),
  });
  await assertFails(reqWithStockBatch.commit());

  await assertSucceeds(
    buyerDb.collection("orders").doc("ord_req").update({
      orderStatus: "cancelled",
      updatedAt: new Date(Date.now() - 390),
    })
  );
  assert.equal((await farmerDb.collection("listings").doc("L_active").get()).data().availableKg, 1000);

  // 2. Cancelling an 'accepted' order WITHOUT restoring stock MUST FAIL
  await assertFails(
    buyerDb.collection("orders").doc("ord_acc_1").update({
      orderStatus: "cancelled",
      updatedAt: new Date(Date.now() - 380),
    })
  );

  // 3. Restoring stock on listing WITHOUT cancelling the order MUST FAIL
  await assertFails(
    buyerDb.collection("listings").doc("L_active").update({
      availableKg: 1400,
      status: "active",
      lastStockOrderId: "ord_acc_1",
      updatedAt: new Date(Date.now() - 370),
    })
  );

  // 4. Restoring stock by the WRONG amount (+100 or +800 instead of +400) MUST FAIL
  for (const badQty of [1100, 1800]) {
    const wrongAmtBatch = buyerDb.batch();
    wrongAmtBatch.update(buyerDb.collection("listings").doc("L_active"), {
      availableKg: badQty,
      status: "active",
      lastStockOrderId: "ord_acc_1",
      updatedAt: new Date(Date.now() - 360),
    });
    wrongAmtBatch.update(buyerDb.collection("orders").doc("ord_acc_1"), {
      orderStatus: "cancelled",
      updatedAt: new Date(Date.now() - 360),
    });
    await assertFails(wrongAmtBatch.commit());
  }

  // 5. Cancelling TWO accepted orders in one batch against ONE +400 listing increment MUST FAIL
  const twoOrdersOneRestore = buyerDb.batch();
  twoOrdersOneRestore.update(buyerDb.collection("listings").doc("L_active"), {
    availableKg: 1400,
    status: "active",
    lastStockOrderId: "ord_acc_1",
    updatedAt: new Date(Date.now() - 350),
  });
  twoOrdersOneRestore.update(buyerDb.collection("orders").doc("ord_acc_1"), {
    orderStatus: "cancelled",
    updatedAt: new Date(Date.now() - 350),
  });
  twoOrdersOneRestore.update(buyerDb.collection("orders").doc("ord_acc_2"), {
    orderStatus: "cancelled",
    updatedAt: new Date(Date.now() - 350),
  });
  await assertFails(twoOrdersOneRestore.commit());

  // 6. Outsider CANNOT restore stock
  await assertFails(
    otherDb.collection("listings").doc("L_active").update({
      availableKg: 1400,
      status: "active",
      lastStockOrderId: "ord_acc_1",
      updatedAt: new Date(Date.now() - 340),
    })
  );

  // 7. Valid atomic cancellation of ord_acc_1 restores 1000 -> 1400
  const validCancelBatch = buyerDb.batch();
  validCancelBatch.update(buyerDb.collection("listings").doc("L_active"), {
    availableKg: 1400,
    status: "active",
    lastStockOrderId: "ord_acc_1",
    updatedAt: new Date(Date.now() - 330),
  });
  validCancelBatch.update(buyerDb.collection("orders").doc("ord_acc_1"), {
    orderStatus: "cancelled",
    updatedAt: new Date(Date.now() - 330),
  });
  await assertSucceeds(validCancelBatch.commit());
  assert.equal((await farmerDb.collection("listings").doc("L_active").get()).data().availableKg, 1400);

  // 8. Attempting to restore stock TWICE for ord_acc_1 MUST FAIL
  await assertFails(
    buyerDb.collection("listings").doc("L_active").update({
      availableKg: 1800,
      status: "active",
      lastStockOrderId: "ord_acc_1",
      updatedAt: new Date(Date.now() - 320),
    })
  );
  const doubleBatch = buyerDb.batch();
  doubleBatch.update(buyerDb.collection("listings").doc("L_active"), {
    availableKg: 1800,
    status: "active",
    lastStockOrderId: "ord_acc_1",
    updatedAt: new Date(Date.now() - 315),
  });
  doubleBatch.update(buyerDb.collection("orders").doc("ord_acc_1"), {
    orderStatus: "cancelled",
    updatedAt: new Date(Date.now() - 315),
  });
  await assertFails(doubleBatch.commit());

  // 9. Cancelling accepted order on 'sold_out' listing MUST flip status back to 'active'
  const keepSoldOutBatch = buyerDb.batch();
  keepSoldOutBatch.update(buyerDb.collection("listings").doc("L_soldout"), {
    availableKg: 300,
    status: "sold_out",
    lastStockOrderId: "ord_soldout",
    updatedAt: new Date(Date.now() - 300),
  });
  keepSoldOutBatch.update(buyerDb.collection("orders").doc("ord_soldout"), {
    orderStatus: "cancelled",
    updatedAt: new Date(Date.now() - 300),
  });
  await assertFails(keepSoldOutBatch.commit());

  const flipActiveBatch = buyerDb.batch();
  flipActiveBatch.update(buyerDb.collection("listings").doc("L_soldout"), {
    availableKg: 300,
    status: "active",
    lastStockOrderId: "ord_soldout",
    updatedAt: new Date(Date.now() - 290),
  });
  flipActiveBatch.update(buyerDb.collection("orders").doc("ord_soldout"), {
    orderStatus: "cancelled",
    updatedAt: new Date(Date.now() - 290),
  });
  await assertSucceeds(flipActiveBatch.commit());
  const restoredSoldOut = (await farmerDb.collection("listings").doc("L_soldout").get()).data();
  assert.equal(restoredSoldOut.availableKg, 300);
  assert.equal(restoredSoldOut.status, "active");

  // 10. Cancelling an accepted order when the listing was deleted MUST still SUCCEED
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("listings").doc("L_deleted").delete();
  });
  await assertSucceeds(
    buyerDb.collection("orders").doc("ord_del_listing").update({
      orderStatus: "cancelled",
      updatedAt: new Date(Date.now() - 280),
    })
  );
  assert.equal((await buyerDb.collection("orders").doc("ord_del_listing").get()).data().orderStatus, "cancelled");
});

test("Account Deletion Order Cleanup: closes open orders, restores accepted stock only (dispatched leaves stock unchanged), anonymizes to Deleted user, clears buyer deliveryLocation", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  const makeListing = (availableKg, status) => ({
    farmerId: FARMER_UID,
    farmerName: "Ramesh Patel",
    cropName: "Sharbati Wheat",
    category: "Grains",
    variety: "MP Sharbati",
    stateRegion: "Madhya Pradesh",
    district: "Sehore",
    mandiHub: "Sehore APMC Mandi",
    pricePerKg: 30.0,
    availableKg,
    minOrderKg: 25,
    qualityGrade: "Grade A",
    harvestWindow: "Ready Now",
    organic: false,
    status,
    createdAt: ts,
    updatedAt: ts,
  });

  const makeOrder = (listingId, qty, status, loc = "Pune APMC") => ({
    buyerId: BUYER_UID,
    buyerName: "Anita Deshmukh",
    farmerId: FARMER_UID,
    farmerName: "Ramesh Patel",
    participantIds: [BUYER_UID, FARMER_UID],
    listingId,
    cropName: "Sharbati Wheat",
    quantityKg: qty,
    pricePerKg: 30.0,
    totalAmount: qty * 30.0,
    orderStatus: status,
    deliveryLocation: loc,
    createdAt: ts,
    updatedAt: ts,
  });

  // --- PART A: BUYER DELETION ---
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("listings").doc("L_b_active").set(makeListing(500, "active"));
    await db.collection("listings").doc("L_b_soldout").set(makeListing(0, "sold_out"));

    await db.collection("orders").doc("b_req").set(makeOrder("L_b_active", 200, "requested", "Pune APMC"));
    await db.collection("orders").doc("b_acc").set(makeOrder("L_b_soldout", 300, "accepted", "Mumbai APMC"));
    await db.collection("orders").doc("b_disp").set(makeOrder("L_b_active", 250, "dispatched", "Nashik APMC"));
    await db.collection("orders").doc("b_deliv").set(makeOrder("L_b_active", 100, "delivered", "Nagpur APMC"));
    await db.collection("orders").doc("b_rej").set(makeOrder("L_b_active", 100, "rejected", "Surat APMC"));
    await db.collection("orders").doc("b_miss").set(makeOrder("L_missing", 120, "accepted", "Thane APMC"));
  });

  // Negative checks on buyer cleanup
  await assertFails(
    buyerDb.collection("orders").doc("b_req").update({
      orderStatus: "cancelled",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    buyerDb.collection("orders").doc("b_req").update({
      orderStatus: "cancelled",
      buyerName: "Fake Name",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    buyerDb.collection("orders").doc("b_deliv").update({
      buyerName: "Deleted user",
      farmerName: "Tampered Farmer",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    buyerDb.collection("orders").doc("b_acc").update({
      orderStatus: "cancelled",
      buyerName: "Deleted user",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    otherDb.collection("orders").doc("b_req").update({
      orderStatus: "cancelled",
      buyerName: "Deleted user",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Attempting to restore stock when closing a DISPATCHED order MUST FAIL
  const badDispRestoreBatch = buyerDb.batch();
  badDispRestoreBatch.update(buyerDb.collection("listings").doc("L_b_active"), {
    availableKg: 750,
    status: "active",
    lastStockOrderId: "b_disp",
    updatedAt: new Date(Date.now() - 390),
  });
  badDispRestoreBatch.update(buyerDb.collection("orders").doc("b_disp"), {
    orderStatus: "cancelled",
    buyerName: "Deleted user",
    deliveryLocation: "",
    updatedAt: new Date(Date.now() - 390),
  });
  await assertFails(badDispRestoreBatch.commit());

  // Buyer closes 'requested' (no stock change)
  await assertSucceeds(
    buyerDb.collection("orders").doc("b_req").update({
      orderStatus: "cancelled",
      buyerName: "Deleted user",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 380),
    })
  );
  assert.equal((await farmerDb.collection("listings").doc("L_b_active").get()).data().availableKg, 500);

  // Buyer closes 'accepted' + restores sold_out listing -> active (0 -> 300)
  const bAccBatch = buyerDb.batch();
  bAccBatch.update(buyerDb.collection("listings").doc("L_b_soldout"), {
    availableKg: 300,
    status: "active",
    lastStockOrderId: "b_acc",
    updatedAt: new Date(Date.now() - 370),
  });
  bAccBatch.update(buyerDb.collection("orders").doc("b_acc"), {
    orderStatus: "cancelled",
    buyerName: "Deleted user",
    deliveryLocation: "",
    updatedAt: new Date(Date.now() - 370),
  });
  await assertSucceeds(bAccBatch.commit());
  const lSoldOutAfter = (await farmerDb.collection("listings").doc("L_b_soldout").get()).data();
  assert.equal(lSoldOutAfter.availableKg, 300);
  assert.equal(lSoldOutAfter.status, "active");

  // Buyer closes 'dispatched' WITHOUT restoring stock (L_b_active remains 500)
  await assertSucceeds(
    buyerDb.collection("orders").doc("b_disp").update({
      orderStatus: "cancelled",
      buyerName: "Deleted user",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 360),
    })
  );
  assert.equal((await farmerDb.collection("listings").doc("L_b_active").get()).data().availableKg, 500);
  const bDispData = (await farmerDb.collection("orders").doc("b_disp").get()).data();
  assert.equal(bDispData.orderStatus, "cancelled");
  assert.equal(bDispData.buyerName, "Deleted user");
  assert.equal(bDispData.deliveryLocation, "");

  // Buyer closes open order referencing deleted listing cleanly
  await assertSucceeds(
    buyerDb.collection("orders").doc("b_miss").update({
      orderStatus: "cancelled",
      buyerName: "Deleted user",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 350),
    })
  );

  // Buyer anonymizes terminal history ('delivered', 'rejected') preserving statuses
  await assertSucceeds(
    buyerDb.collection("orders").doc("b_deliv").update({
      orderStatus: "delivered",
      buyerName: "Deleted user",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 340),
    })
  );
  await assertSucceeds(
    buyerDb.collection("orders").doc("b_rej").update({
      orderStatus: "rejected",
      buyerName: "Deleted user",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 330),
    })
  );

  // Re-running buyer anonymization / double stock restore MUST FAIL
  const bAccRetryBatch = buyerDb.batch();
  bAccRetryBatch.update(buyerDb.collection("listings").doc("L_b_soldout"), {
    availableKg: 600,
    status: "active",
    lastStockOrderId: "b_acc",
    updatedAt: new Date(Date.now() - 320),
  });
  bAccRetryBatch.update(buyerDb.collection("orders").doc("b_acc"), {
    orderStatus: "cancelled",
    buyerName: "Deleted user",
    deliveryLocation: "",
    updatedAt: new Date(Date.now() - 320),
  });
  await assertFails(bAccRetryBatch.commit());

  // --- PART B: FARMER DELETION ---
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("listings").doc("L_f_active").set(makeListing(100, "active"));
    await db.collection("listings").doc("L_f_soldout").set(makeListing(0, "sold_out"));

    await db.collection("orders").doc("f_req").set(makeOrder("L_f_active", 150, "requested", "Indore APMC"));
    await db.collection("orders").doc("f_acc").set(makeOrder("L_f_soldout", 200, "accepted", "Bhopal APMC"));
    await db.collection("orders").doc("f_disp").set(makeOrder("L_f_active", 300, "dispatched", "Ujjain APMC"));
    await db.collection("orders").doc("f_deliv").set(makeOrder("L_f_active", 50, "delivered", "Dewas APMC"));
  });

  // Farmer CANNOT clear buyer's deliveryLocation or modify buyerName
  await assertFails(
    farmerDb.collection("orders").doc("f_req").update({
      orderStatus: "cancelled",
      farmerName: "Deleted user",
      deliveryLocation: "",
      updatedAt: new Date(Date.now() - 290),
    })
  );
  await assertFails(
    farmerDb.collection("orders").doc("f_req").update({
      orderStatus: "cancelled",
      farmerName: "Deleted user",
      buyerName: "Deleted user",
      updatedAt: new Date(Date.now() - 290),
    })
  );
  // Farmer CANNOT close f_acc without restoring L_f_soldout stock while L_f_soldout exists
  await assertFails(
    farmerDb.collection("orders").doc("f_acc").update({
      orderStatus: "cancelled",
      farmerName: "Deleted user",
      updatedAt: new Date(Date.now() - 285),
    })
  );

  // Farmer closes f_req -> cancelled + Deleted user, deliveryLocation preserved
  await assertSucceeds(
    farmerDb.collection("orders").doc("f_req").update({
      orderStatus: "cancelled",
      farmerName: "Deleted user",
      updatedAt: new Date(Date.now() - 280),
    })
  );
  assert.equal((await buyerDb.collection("orders").doc("f_req").get()).data().deliveryLocation, "Indore APMC");

  // Farmer closes f_acc atomically with stock restoration (sold_out 0 -> 200 active)
  const fAccBatch = farmerDb.batch();
  fAccBatch.update(farmerDb.collection("listings").doc("L_f_soldout"), {
    availableKg: 200,
    status: "active",
    lastStockOrderId: "f_acc",
    updatedAt: new Date(Date.now() - 270),
  });
  fAccBatch.update(farmerDb.collection("orders").doc("f_acc"), {
    orderStatus: "cancelled",
    farmerName: "Deleted user",
    updatedAt: new Date(Date.now() - 270),
  });
  await assertSucceeds(fAccBatch.commit());
  assert.equal((await farmerDb.collection("listings").doc("L_f_soldout").get()).data().status, "active");

  // Farmer closes f_disp WITHOUT restoring stock (L_f_active remains 100)
  await assertSucceeds(
    farmerDb.collection("orders").doc("f_disp").update({
      orderStatus: "cancelled",
      farmerName: "Deleted user",
      updatedAt: new Date(Date.now() - 260),
    })
  );
  assert.equal((await farmerDb.collection("listings").doc("L_f_active").get()).data().availableKg, 100);
  const fDispData = (await buyerDb.collection("orders").doc("f_disp").get()).data();
  assert.equal(fDispData.orderStatus, "cancelled");
  assert.equal(fDispData.farmerName, "Deleted user");
  assert.equal(fDispData.deliveryLocation, "Ujjain APMC");

  // Farmer anonymizes delivered history preserving status & buyer deliveryLocation
  await assertSucceeds(
    farmerDb.collection("orders").doc("f_deliv").update({
      orderStatus: "delivered",
      farmerName: "Deleted user",
      updatedAt: new Date(Date.now() - 250),
    })
  );
  const fDelivData = (await buyerDb.collection("orders").doc("f_deliv").get()).data();
  assert.equal(fDelivData.orderStatus, "delivered");
  assert.equal(fDelivData.farmerName, "Deleted user");
  assert.equal(fDelivData.deliveryLocation, "Dewas APMC");

  // Farmer then deletes their listings as next step of account deletion
  await assertSucceeds(farmerDb.collection("listings").doc("L_f_active").delete());
  await assertSucceeds(farmerDb.collection("listings").doc("L_f_soldout").delete());
});

test("Phase 4 Privacy & Photos: opt-in farmerPhone on accepted orders only, listing photoUrl/photoStoragePath rules", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const ts = validTimestamp();

  // 1. User phone opt-in validation
  await assertFails(
    farmerDb.collection("users").doc(FARMER_UID).set({
      userId: FARMER_UID,
      displayName: "Ramesh Patel",
      role: "farmer",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      farmOrBusinessName: "Green Valley Farm",
      allowBuyerCalls: true,
      phoneNumber: "",
      ageYears: 38,
      isAdultConfirmed: true,
      consentStatus: "self_declared_adult",
      consentPolicyVersion: "DPDP-2025-v2-18Plus",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    farmerDb.collection("users").doc(FARMER_UID).set({
      userId: FARMER_UID,
      displayName: "Ramesh Patel",
      role: "farmer",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      farmOrBusinessName: "Green Valley Farm",
      allowBuyerCalls: true,
      phoneNumber: "123",
      ageYears: 38,
      isAdultConfirmed: true,
      consentStatus: "self_declared_adult",
      consentPolicyVersion: "DPDP-2025-v2-18Plus",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).set({
      userId: FARMER_UID,
      displayName: "Ramesh Patel",
      role: "farmer",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      farmOrBusinessName: "Green Valley Farm",
      allowBuyerCalls: true,
      phoneNumber: "+919876543210",
      ageYears: 38,
      isAdultConfirmed: true,
      consentStatus: "self_declared_adult",
      consentPolicyVersion: "DPDP-2025-v2-18Plus",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Buyer cannot read farmer's /users doc (phone remains private until order accepted)
  await assertFails(buyerDb.collection("users").doc(FARMER_UID).get());

  // 2. Listing photo URL & storage path rules
  await assertFails(
    farmerDb.collection("listings").doc("listing_bad_url").set({
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      cropName: "Tomato",
      category: "Vegetables",
      variety: "Desi",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      mandiHub: "Sehore APMC",
      pricePerKg: 25.0,
      availableKg: 200,
      minOrderKg: 20,
      qualityGrade: "Grade A",
      harvestWindow: "Ready Now",
      organic: false,
      status: "active",
      photoUrl: "http://insecure.example.com/photo.jpg",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    farmerDb.collection("listings").doc("listing_bad_path").set({
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      cropName: "Tomato",
      category: "Vegetables",
      variety: "Desi",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      mandiHub: "Sehore APMC",
      pricePerKg: 25.0,
      availableKg: 200,
      minOrderKg: 20,
      qualityGrade: "Grade A",
      harvestWindow: "Ready Now",
      organic: false,
      status: "active",
      photoUrl: "https://firebasestorage.googleapis.com/v0/b/app/o/photo.jpg",
      photoStoragePath: `listing_photos/${BUYER_UID}/listing_bad_path/crop.jpg`,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    farmerDb.collection("listings").doc("listing_photo_ok").set({
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      cropName: "Tomato",
      category: "Vegetables",
      variety: "Desi",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      mandiHub: "Sehore APMC",
      pricePerKg: 25.0,
      availableKg: 500,
      minOrderKg: 20,
      qualityGrade: "Grade A",
      harvestWindow: "Ready Now",
      organic: false,
      status: "active",
      photoUrl: "https://firebasestorage.googleapis.com/v0/b/app/o/crop.jpg?alt=media",
      photoStoragePath: `listing_photos/${FARMER_UID}/listing_photo_ok/crop.jpg`,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Order farmerPhone lifecycle (seed buyer role + second listing for cancel test)
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedUserRole(ctx, BUYER_UID, "buyer");
  });
  await assertSucceeds(
    farmerDb.collection("listings").doc("listing_photo_cancel").set({
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      cropName: "Tomato",
      category: "Vegetables",
      variety: "Desi",
      stateRegion: "Madhya Pradesh",
      district: "Sehore",
      mandiHub: "Sehore APMC Mandi",
      pricePerKg: 25.0,
      availableKg: 500,
      minOrderKg: 10,
      qualityGrade: "Grade A",
      harvestWindow: "Ready Now",
      organic: false,
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const phoneOkOrderId = `${BUYER_UID}_listing_photo_ok`;
  const phoneCancelOrderId = `${BUYER_UID}_listing_photo_cancel`;

  // Disallowed on order create
  await assertFails(
    buyerDb.collection("orders").doc(phoneOkOrderId).set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_photo_ok",
      cropName: "Tomato",
      quantityKg: 50,
      pricePerKg: 25.0,
      totalAmount: 1250.0,
      orderStatus: "requested",
      farmerPhone: "+919876543210",
      deliveryLocation: "Vashi APMC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    buyerDb.collection("orders").doc(phoneOkOrderId).set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_photo_ok",
      cropName: "Tomato",
      quantityKg: 50,
      pricePerKg: 25.0,
      totalAmount: 1250.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    buyerDb.collection("orders").doc(phoneCancelOrderId).set({
      buyerId: BUYER_UID,
      buyerName: "Anita Deshmukh",
      farmerId: FARMER_UID,
      farmerName: "Ramesh Patel",
      participantIds: [BUYER_UID, FARMER_UID],
      listingId: "listing_photo_cancel",
      cropName: "Tomato",
      quantityKg: 50,
      pricePerKg: 25.0,
      totalAmount: 1250.0,
      orderStatus: "requested",
      deliveryLocation: "Vashi APMC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Farmer attaches opted-in phone only on requested -> accepted
  const acceptWithPhone = farmerDb.batch();
  acceptWithPhone.update(farmerDb.collection("listings").doc("listing_photo_ok"), {
    availableKg: 450,
    status: "active",
    updatedAt: new Date(Date.now() - 400),
  });
  acceptWithPhone.update(farmerDb.collection("orders").doc(phoneOkOrderId), {
    orderStatus: "accepted",
    farmerPhone: "+919876543210",
    updatedAt: new Date(Date.now() - 400),
  });
  await assertSucceeds(acceptWithPhone.commit());

  const acceptCancelOrder = farmerDb.batch();
  acceptCancelOrder.update(farmerDb.collection("listings").doc("listing_photo_cancel"), {
    availableKg: 450,
    status: "active",
    updatedAt: new Date(Date.now() - 390),
  });
  acceptCancelOrder.update(farmerDb.collection("orders").doc(phoneCancelOrderId), {
    orderStatus: "accepted",
    farmerPhone: "+919876543210",
    updatedAt: new Date(Date.now() - 390),
  });
  await assertSucceeds(acceptCancelOrder.commit());

  // Farmer preserves phone on accepted -> dispatched; cannot tamper phone
  await assertFails(
    farmerDb.collection("orders").doc(phoneOkOrderId).update({
      orderStatus: "dispatched",
      farmerPhone: "+919999999999",
      updatedAt: new Date(Date.now() - 350),
    })
  );
  await assertSucceeds(
    farmerDb.collection("orders").doc(phoneOkOrderId).update({
      orderStatus: "dispatched",
      updatedAt: new Date(Date.now() - 340),
    })
  );

  // Buyer confirming delivery WITHOUT clearing non-empty farmerPhone fails
  await assertFails(
    buyerDb.collection("orders").doc(phoneOkOrderId).update({
      orderStatus: "delivered",
      updatedAt: new Date(Date.now() - 320),
    })
  );

  // Buyer confirming delivery while clearing farmerPhone to "" succeeds
  await assertSucceeds(
    buyerDb.collection("orders").doc(phoneOkOrderId).update({
      orderStatus: "delivered",
      farmerPhone: "",
      updatedAt: new Date(Date.now() - 310),
    })
  );

  // Buyer cancelling accepted order restores stock and clears farmerPhone to ""
  const cancelWithoutClearingPhone = buyerDb.batch();
  cancelWithoutClearingPhone.update(buyerDb.collection("listings").doc("listing_photo_cancel"), {
    availableKg: 500,
    status: "active",
    lastStockOrderId: phoneCancelOrderId,
    updatedAt: new Date(Date.now() - 290),
  });
  cancelWithoutClearingPhone.update(buyerDb.collection("orders").doc(phoneCancelOrderId), {
    orderStatus: "cancelled",
    updatedAt: new Date(Date.now() - 290),
  });
  await assertFails(cancelWithoutClearingPhone.commit());

  const cancelAndClearPhone = buyerDb.batch();
  cancelAndClearPhone.update(buyerDb.collection("listings").doc("listing_photo_cancel"), {
    availableKg: 500,
    status: "active",
    lastStockOrderId: phoneCancelOrderId,
    updatedAt: new Date(Date.now() - 280),
  });
  cancelAndClearPhone.update(buyerDb.collection("orders").doc(phoneCancelOrderId), {
    orderStatus: "cancelled",
    farmerPhone: "",
    updatedAt: new Date(Date.now() - 280),
  });
  await assertSucceeds(cancelAndClearPhone.commit());
});

test("Stage 1 Trust & Safety: post-delivery 1-5 star ratings (once per order), atomic farmer stats, and abuse blocks", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  const makeOrder = (buyerId, status) => ({
    buyerId,
    buyerName: "Test Buyer",
    farmerId: FARMER_UID,
    farmerName: "Ramesh Patel",
    participantIds: [buyerId, FARMER_UID],
    listingId: "listing_rate_1",
    cropName: "Sharbati Wheat",
    quantityKg: 100,
    pricePerKg: 30.0,
    totalAmount: 3000.0,
    orderStatus: status,
    deliveryLocation: "Vashi APMC",
    createdAt: ts,
    updatedAt: ts,
  });

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("orders").doc("ord_delivered_1").set(makeOrder(BUYER_UID, "delivered"));
    await db.collection("orders").doc("ord_delivered_2").set(makeOrder(OTHER_UID, "delivered"));
    await db.collection("orders").doc("ord_dispatched").set(makeOrder(BUYER_UID, "dispatched"));
    await db.collection("orders").doc("ord_accepted").set(makeOrder(BUYER_UID, "accepted"));
  });

  // 1. Rating non-delivered order MUST FAIL (even atomically)
  for (const ordId of ["ord_dispatched", "ord_accepted"]) {
    const b = buyerDb.batch();
    b.set(buyerDb.collection("ratings").doc(ordId), {
      orderId: ordId,
      listingId: "listing_rate_1",
      farmerId: FARMER_UID,
      buyerId: BUYER_UID,
      stars: 5,
      comment: "Early",
      createdAt: ts,
    });
    b.update(buyerDb.collection("orders").doc(ordId), {
      buyerRating: 5,
      updatedAt: new Date(Date.now() - 400),
    });
    b.set(buyerDb.collection("farmer_rating_stats").doc(FARMER_UID), {
      farmerId: FARMER_UID,
      ratingSum: 5,
      ratingCount: 1,
      averageRating: 5.0,
      lastRatingOrderId: ordId,
      updatedAt: ts,
    });
    await assertFails(b.commit());
  }

  // 2. Outsider/farmer CANNOT rate someone else's delivered order
  const outsiderBatch = otherDb.batch();
  outsiderBatch.set(otherDb.collection("ratings").doc("ord_delivered_1"), {
    orderId: "ord_delivered_1",
    listingId: "listing_rate_1",
    farmerId: FARMER_UID,
    buyerId: OTHER_UID,
    stars: 1,
    createdAt: ts,
  });
  outsiderBatch.update(otherDb.collection("orders").doc("ord_delivered_1"), {
    buyerRating: 1,
    updatedAt: new Date(Date.now() - 390),
  });
  outsiderBatch.set(otherDb.collection("farmer_rating_stats").doc(FARMER_UID), {
    farmerId: FARMER_UID,
    ratingSum: 1,
    ratingCount: 1,
    averageRating: 1.0,
    lastRatingOrderId: "ord_delivered_1",
    updatedAt: ts,
  });
  await assertFails(outsiderBatch.commit());

  // Farmer CANNOT rate their own delivered order
  const farmerSelfRate = farmerDb.batch();
  farmerSelfRate.set(farmerDb.collection("ratings").doc("ord_delivered_1"), {
    orderId: "ord_delivered_1",
    listingId: "listing_rate_1",
    farmerId: FARMER_UID,
    buyerId: FARMER_UID,
    stars: 5,
    createdAt: ts,
  });
  farmerSelfRate.update(farmerDb.collection("orders").doc("ord_delivered_1"), {
    buyerRating: 5,
    updatedAt: new Date(Date.now() - 390),
  });
  await assertFails(farmerSelfRate.commit());

  // 3. Direct spoofing of farmer_rating_stats WITHOUT paired rating MUST FAIL
  await assertFails(
    otherDb.collection("farmer_rating_stats").doc(FARMER_UID).set({
      farmerId: FARMER_UID,
      ratingSum: 5,
      ratingCount: 1,
      averageRating: 5.0,
      lastRatingOrderId: "ord_delivered_1",
      updatedAt: ts,
    })
  );

  // 4. Out-of-range stars (0 or 6) MUST FAIL
  for (const badStars of [0, 6]) {
    const badStarBatch = buyerDb.batch();
    badStarBatch.set(buyerDb.collection("ratings").doc("ord_delivered_1"), {
      orderId: "ord_delivered_1",
      listingId: "listing_rate_1",
      farmerId: FARMER_UID,
      buyerId: BUYER_UID,
      stars: badStars,
      createdAt: ts,
    });
    badStarBatch.update(buyerDb.collection("orders").doc("ord_delivered_1"), {
      buyerRating: badStars,
      updatedAt: new Date(Date.now() - 380),
    });
    await assertFails(badStarBatch.commit());
  }

  // 5. Rating without updating order.buyerRating or farmer_rating_stats MUST FAIL
  await assertFails(
    buyerDb.collection("ratings").doc("ord_delivered_1").set({
      orderId: "ord_delivered_1",
      listingId: "listing_rate_1",
      farmerId: FARMER_UID,
      buyerId: BUYER_UID,
      stars: 5,
      createdAt: ts,
    })
  );
  await assertFails(
    buyerDb.collection("orders").doc("ord_delivered_1").update({
      buyerRating: 5,
      updatedAt: new Date(Date.now() - 375),
    })
  );

  // 6. Valid 1st rating (5 stars) atomically creates rating, sets buyerRating, creates stats (avg = 5.0, count = 1)
  const firstRate = buyerDb.batch();
  firstRate.set(buyerDb.collection("ratings").doc("ord_delivered_1"), {
    orderId: "ord_delivered_1",
    listingId: "listing_rate_1",
    farmerId: FARMER_UID,
    buyerId: BUYER_UID,
    stars: 5,
    comment: "Clean grain and timely delivery.",
    createdAt: ts,
  });
  firstRate.update(buyerDb.collection("orders").doc("ord_delivered_1"), {
    buyerRating: 5,
    updatedAt: new Date(Date.now() - 350),
  });
  firstRate.set(buyerDb.collection("farmer_rating_stats").doc(FARMER_UID), {
    farmerId: FARMER_UID,
    ratingSum: 5,
    ratingCount: 1,
    averageRating: 5.0,
    lastRatingOrderId: "ord_delivered_1",
    updatedAt: ts,
  });
  await assertSucceeds(firstRate.commit());

  const statsAfter1 = (await farmerDb.collection("farmer_rating_stats").doc(FARMER_UID).get()).data();
  assert.equal(statsAfter1.ratingCount, 1);
  assert.equal(statsAfter1.ratingSum, 5);
  assert.equal(statsAfter1.averageRating, 5.0);

  // 7. Attempting to rate ord_delivered_1 a SECOND time MUST FAIL
  const secondRateSameOrder = buyerDb.batch();
  secondRateSameOrder.set(buyerDb.collection("ratings").doc("ord_delivered_1"), {
    orderId: "ord_delivered_1",
    listingId: "listing_rate_1",
    farmerId: FARMER_UID,
    buyerId: BUYER_UID,
    stars: 4,
    createdAt: ts,
  });
  secondRateSameOrder.update(buyerDb.collection("orders").doc("ord_delivered_1"), {
    buyerRating: 4,
    updatedAt: new Date(Date.now() - 300),
  });
  secondRateSameOrder.update(buyerDb.collection("farmer_rating_stats").doc(FARMER_UID), {
    ratingSum: 9,
    ratingCount: 2,
    averageRating: 4.5,
    lastRatingOrderId: "ord_delivered_1",
    updatedAt: ts,
  });
  await assertFails(secondRateSameOrder.commit());

  // Attempting to update or delete an existing rating MUST FAIL
  await assertFails(buyerDb.collection("ratings").doc("ord_delivered_1").update({ stars: 2 }));
  await assertFails(buyerDb.collection("ratings").doc("ord_delivered_1").delete());
  await assertFails(farmerDb.collection("farmer_rating_stats").doc(FARMER_UID).delete());

  // 8. Valid 2nd rating (3 stars) by OTHER_UID updates stats atomically (sum=8, count=2, avg=4.0)
  const secondRate = otherDb.batch();
  secondRate.set(otherDb.collection("ratings").doc("ord_delivered_2"), {
    orderId: "ord_delivered_2",
    listingId: "listing_rate_1",
    farmerId: FARMER_UID,
    buyerId: OTHER_UID,
    stars: 3,
    comment: "Good overall.",
    createdAt: ts,
  });
  secondRate.update(otherDb.collection("orders").doc("ord_delivered_2"), {
    buyerRating: 3,
    updatedAt: new Date(Date.now() - 250),
  });
  secondRate.update(otherDb.collection("farmer_rating_stats").doc(FARMER_UID), {
    ratingSum: 8,
    ratingCount: 2,
    averageRating: 4.0,
    lastRatingOrderId: "ord_delivered_2",
    updatedAt: ts,
  });
  await assertSucceeds(secondRate.commit());

  const statsAfter2 = (await buyerDb.collection("farmer_rating_stats").doc(FARMER_UID).get()).data();
  assert.equal(statsAfter2.ratingCount, 2);
  assert.equal(statsAfter2.ratingSum, 8);
  assert.equal(statsAfter2.averageRating, 4.0);
});

test("Stage 1 Trust & Safety: reports collection (write-only for users, admin-read-only) & blocked_users isolation", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  // --- REPORTS ---
  // Valid report submission succeeds
  await assertSucceeds(
    buyerDb.collection("reports").doc("rep_1").set({
      reporterId: BUYER_UID,
      targetType: "listing",
      targetId: "listing_1",
      reportedUserId: FARMER_UID,
      reasonCode: "misleading",
      details: "Price listed does not match bag quality.",
      status: "submitted",
      createdAt: ts,
    })
  );

  // Reporter CANNOT read, list, update, or delete reports (admin-only read)
  await assertFails(buyerDb.collection("reports").doc("rep_1").get());
  await assertFails(buyerDb.collection("reports").get());
  await assertFails(buyerDb.collection("reports").where("reporterId", "==", BUYER_UID).get());
  await assertFails(buyerDb.collection("reports").doc("rep_1").update({ details: "Edited" }));
  await assertFails(buyerDb.collection("reports").doc("rep_1").delete());

  // Other users CANNOT read or list reports
  await assertFails(farmerDb.collection("reports").doc("rep_1").get());
  await assertFails(otherDb.collection("reports").get());

  // Spoofing reporterId or self-reporting MUST FAIL
  await assertFails(
    otherDb.collection("reports").doc("rep_spoof").set({
      reporterId: BUYER_UID,
      targetType: "listing",
      targetId: "listing_1",
      reportedUserId: FARMER_UID,
      reasonCode: "scam_fraud",
      status: "submitted",
      createdAt: ts,
    })
  );
  await assertFails(
    buyerDb.collection("reports").doc("rep_self").set({
      reporterId: BUYER_UID,
      targetType: "user",
      targetId: BUYER_UID,
      reportedUserId: BUYER_UID,
      reasonCode: "other",
      status: "submitted",
      createdAt: ts,
    })
  );

  // --- BLOCKED USERS ---
  // Owner can block another user, list own blocked users, and unblock
  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).collection("blocked_users").doc(FARMER_UID).set({
      blockedUserId: FARMER_UID,
      blockedUserName: "Ramesh Patel",
      reason: "Unresponsive to quality check",
      createdAt: ts,
    })
  );
  const blockedSnap = await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).collection("blocked_users").get()
  );
  assert.equal(blockedSnap.size, 1);

  // Blocking self MUST FAIL
  await assertFails(
    buyerDb.collection("users").doc(BUYER_UID).collection("blocked_users").doc(BUYER_UID).set({
      blockedUserId: BUYER_UID,
      blockedUserName: "Self",
      createdAt: ts,
    })
  );

  // Another user CANNOT read, create, update, or delete owner's blocked_users
  await assertFails(farmerDb.collection("users").doc(BUYER_UID).collection("blocked_users").get());
  await assertFails(
    otherDb.collection("users").doc(BUYER_UID).collection("blocked_users").doc(FARMER_UID).delete()
  );

  // Owner can delete block (unblock or account deletion cleanup)
  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).collection("blocked_users").doc(FARMER_UID).delete()
  );
});

test("Phase 1 AI Reports: owner create/list/delete with strict schema, cross-user and update denied", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = validTimestamp();

  // Valid reports across chat, disease, and harvest
  for (const feature of ["chat", "disease", "harvest"]) {
    await assertSucceeds(
      farmerDb
        .collection("users")
        .doc(FARMER_UID)
        .collection("ai_reports")
        .doc(`ai_rep_${feature}`)
        .set({
          userId: FARMER_UID,
          feature,
          reason: "Mentions pesticide dose or unsafe instruction",
          timestamp: ts,
        })
    );
  }

  // Invalid feature MUST FAIL
  await assertFails(
    farmerDb
      .collection("users")
      .doc(FARMER_UID)
      .collection("ai_reports")
      .doc("ai_rep_bad_feat")
      .set({
        userId: FARMER_UID,
        feature: "weather",
        reason: "Incorrect advice",
        timestamp: ts,
      })
  );

  // Extra unexpected field MUST FAIL
  await assertFails(
    farmerDb
      .collection("users")
      .doc(FARMER_UID)
      .collection("ai_reports")
      .doc("ai_rep_extra")
      .set({
        userId: FARMER_UID,
        feature: "chat",
        reason: "Incorrect advice",
        timestamp: ts,
        extra: "not allowed",
      })
  );

  // Too-short reason MUST FAIL
  await assertFails(
    farmerDb
      .collection("users")
      .doc(FARMER_UID)
      .collection("ai_reports")
      .doc("ai_rep_short")
      .set({
        userId: FARMER_UID,
        feature: "chat",
        reason: "no",
        timestamp: ts,
      })
  );

  // Cross-user read/create/delete MUST FAIL
  await assertFails(otherDb.collection("users").doc(FARMER_UID).collection("ai_reports").get());
  await assertFails(
    otherDb
      .collection("users")
      .doc(FARMER_UID)
      .collection("ai_reports")
      .doc("ai_rep_spoof")
      .set({
        userId: FARMER_UID,
        feature: "chat",
        reason: "Spoofed report",
        timestamp: ts,
      })
  );
  await assertFails(
    otherDb.collection("users").doc(FARMER_UID).collection("ai_reports").doc("ai_rep_chat").delete()
  );

  // Updates are disallowed
  await assertFails(
    farmerDb
      .collection("users")
      .doc(FARMER_UID)
      .collection("ai_reports")
      .doc("ai_rep_chat")
      .update({ reason: "Tampered reason" })
  );

  // Owner can list & delete (account deletion cleanup)
  const snap = await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).collection("ai_reports").get()
  );
  assert.equal(snap.size, 3);
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_UID).collection("ai_reports").doc("ai_rep_chat").delete()
  );
});

test("Phase 3 Role Enforcement & Order Abuse Limit: role-gated creates, deterministic {buyerId}_{listingId} order ID, duplicate blocked", async () => {
  const farmerDb = testEnv.authenticatedContext(FARMER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherBuyerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const noProfileDb = testEnv.authenticatedContext("no_profile_user").firestore();
  const ts = validTimestamp();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedUserRole(ctx, FARMER_UID, "farmer");
    await seedUserRole(ctx, BUYER_UID, "buyer");
    await seedUserRole(ctx, OTHER_UID, "buyer");
  });

  const listingPayload = (ownerUid) => ({
    farmerId: ownerUid,
    farmerName: "Ramesh Patel",
    cropName: "Turmeric",
    category: "Spices",
    variety: "Salem",
    stateRegion: "Madhya Pradesh",
    district: "Sehore",
    mandiHub: "Sehore APMC Mandi",
    pricePerKg: 120.0,
    availableKg: 500,
    minOrderKg: 20,
    qualityGrade: "Grade A",
    harvestWindow: "Ready Now",
    organic: true,
    status: "active",
    createdAt: ts,
    updatedAt: ts,
  });

  const demandPayload = (ownerUid) => ({
    buyerId: ownerUid,
    buyerName: "Anita Deshmukh",
    businessName: "Fresh Traders",
    cropName: "Turmeric",
    category: "Spices",
    requiredKg: 100,
    targetPricePerKg: 115.0,
    stateRegion: "Madhya Pradesh",
    mandiHub: "Indore APMC",
    status: "open",
    createdAt: ts,
    updatedAt: ts,
  });

  // Role enforcement: listings require 'farmer'
  await assertFails(buyerDb.collection("listings").doc("l_by_buyer").set(listingPayload(BUYER_UID)));
  await assertFails(noProfileDb.collection("listings").doc("l_no_prof").set(listingPayload("no_profile_user")));
  await assertSucceeds(farmerDb.collection("listings").doc("l_by_farmer").set(listingPayload(FARMER_UID)));

  // Role enforcement: buyer_demands require 'buyer'
  await assertFails(farmerDb.collection("buyer_demands").doc("d_by_farmer").set(demandPayload(FARMER_UID)));
  await assertFails(noProfileDb.collection("buyer_demands").doc("d_no_prof").set(demandPayload("no_profile_user")));
  await assertSucceeds(buyerDb.collection("buyer_demands").doc("d_by_buyer").set(demandPayload(BUYER_UID)));

  const orderPayload = (buyerUid, buyerName) => ({
    buyerId: buyerUid,
    buyerName,
    farmerId: FARMER_UID,
    farmerName: "Ramesh Patel",
    participantIds: [buyerUid, FARMER_UID],
    listingId: "l_by_farmer",
    cropName: "Turmeric",
    quantityKg: 50,
    pricePerKg: 120.0,
    totalAmount: 6000.0,
    orderStatus: "requested",
    deliveryLocation: "Indore APMC",
    createdAt: ts,
    updatedAt: ts,
  });

  // Role enforcement: farmer cannot create orders
  await assertFails(
    farmerDb.collection("orders").doc(`${FARMER_UID}_l_by_farmer`).set(orderPayload(FARMER_UID, "Ramesh"))
  );

  // Non-deterministic order ID denied
  await assertFails(
    buyerDb.collection("orders").doc("random_order_id_123").set(orderPayload(BUYER_UID, "Anita Deshmukh"))
  );

  // First deterministic order succeeds
  const detId = `${BUYER_UID}_l_by_farmer`;
  await assertSucceeds(
    buyerDb.collection("orders").doc(detId).set(orderPayload(BUYER_UID, "Anita Deshmukh"))
  );

  // Duplicate order by same buyer for same listing denied
  await assertFails(
    buyerDb.collection("orders").doc(detId).set({
      ...orderPayload(BUYER_UID, "Anita Deshmukh"),
      quantityKg: 60,
      totalAmount: 7200.0,
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Different buyer CAN create their own deterministic order for the same listing
  await assertSucceeds(
    otherBuyerDb.collection("orders").doc(`${OTHER_UID}_l_by_farmer`).set(orderPayload(OTHER_UID, "Vikram"))
  );
});
