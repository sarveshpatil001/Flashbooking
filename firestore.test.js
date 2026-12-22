const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CUSTOMER_UID = "customer_alice";
const OTHER_CUSTOMER_UID = "customer_bob";
const TECH_UID = "tech_rajesh";
const OTHER_TECH_UID = "tech_sunil";
const ADMIN_UID = "admin_sarvesh";
const ADMIN_EMAIL = "sarveshpatil837@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

async function seedCatalog() {
  const ts = pastDate(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("societies").doc("soc_vazirabad").set({
      name: "Godavari Heights",
      area: "Vazirabad",
      city: "Nanded",
      state: "Maharashtra",
      pincode: "431601",
      totalFlats: 120,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("service_categories").doc("cat_ac").set({
      name: "AC Repair & Servicing",
      description: "Split and window AC servicing, gas refill, and diagnostics.",
      iconKey: "ac",
      baseInspectionFee: 249,
      active: true,
      sortOrder: 1,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("service_packages").doc("pkg_ac_inspect").set({
      categoryId: "cat_ac",
      title: "AC Diagnosis & Repair Quote",
      description: "Thorough inspection followed by itemized repair quote.",
      basePrice: 249,
      requiresQuoteApproval: true,
      estimatedMinutes: 60,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("service_packages").doc("pkg_ac_foam").set({
      categoryId: "cat_ac",
      title: "Fixed-Price Foam Jet Wash",
      description: "Authorized fixed-scope AC deep clean without extra quote step.",
      basePrice: 599,
      requiresQuoteApproval: false,
      estimatedMinutes: 45,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("group_booking_campaigns").doc("camp_ac_summer").set({
      societyId: "soc_vazirabad",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      title: "Summer AC Deep Clean Drive",
      description: "Bundle 10 flats at Godavari Heights to unlock 20% off.",
      minParticipants: 5,
      targetParticipants: 10,
      discountPercent: 20,
      participantCount: 4,
      deadlineLabel: "Ends Sunday",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

async function seedVerifiedTech(uid = TECH_UID) {
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(uid).set({
      userId: uid,
      displayName: "Rajesh Tech",
      email: "rajesh@flashbook.in",
      role: "TECHNICIAN",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("technician_profiles").doc(uid).set({
      userId: uid,
      displayName: "Rajesh Tech",
      specializations: ["AC"],
      experienceYears: 5,
      verified: true,
      available: true,
      ratingAvg: 4.8,
      completedJobs: 12,
      commissionPercent: 15,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write Flashbook collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("societies").get());
  await assertFails(unauth.collection("bookings").get());
  await assertFails(unauth.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(unauth.collection("audit_logs").get());
});

test("User profile creation blocks self-assigned ADMIN or TECHNICIAN roles", async () => {
  const ts = pastDate();
  const alice = testEnv.authenticatedContext(CUSTOMER_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(
    alice.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Kulkarni",
      email: "alice@example.com",
      role: "ADMIN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    alice.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Kulkarni",
      email: "alice@example.com",
      role: "TECHNICIAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot spoof someone else's email on profile creation
  await assertFails(
    testEnv.authenticatedContext("evil_email_uid", {
      email: "evil@example.com",
      email_verified: true,
    }).firestore().collection("users").doc("evil_email_uid").set({
      userId: "evil_email_uid",
      displayName: "Evil User",
      email: ADMIN_EMAIL,
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Kulkarni",
      email: "alice@example.com",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot escalate role on update
  await assertFails(
    alice.collection("users").doc(CUSTOMER_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );
});

test("Email spoofing with email_verified=false is denied admin privileges", async () => {
  const ts = pastDate();
  const spoofed = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofed.collection("societies").doc("soc_fake").set({
      name: "Fake Society",
      area: "Vazirabad",
      city: "Nanded",
      state: "Maharashtra",
      pincode: "431601",
      totalFlats: 50,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const realAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    realAdmin.collection("societies").doc("soc_real").set({
      name: "Sahyadri Residency",
      area: "Taroda Bk",
      city: "Nanded",
      state: "Maharashtra",
      pincode: "431605",
      totalFlats: 80,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Customer booking isolation, query alignment, and strict lifecycle transitions", async () => {
  await seedCatalog();
  await seedVerifiedTech();
  const ts = pastDate(8000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("society_memberships").doc(CUSTOMER_UID + "_soc_vazirabad").set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "402",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    });
    await ctx.firestore().collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Resident",
      email: "alice@example.com",
      phone: "+919876543210",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bob = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();
  const otherTech = testEnv.authenticatedContext(OTHER_TECH_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Customer cannot inject assignedTechnicianId on create
  await assertFails(
    alice.collection("bookings").doc("bk_bad").set({
      bookingCode: "FB-2026-0001",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_inspect",
      assignedTechnicianId: TECH_UID,
      status: "REQUESTED",
      preferredSlot: "Tomorrow 10 AM",
      issueSummary: "AC not cooling properly",
      discountPercent: 0,
      requiresQuoteApproval: true,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid customer booking create
  await assertSucceeds(
    alice.collection("bookings").doc("bk_1").set({
      bookingCode: "FB-2026-0001",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_inspect",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 10 AM",
      issueSummary: "Split AC blowing warm air since morning",
      discountPercent: 0,
      requiresQuoteApproval: true,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read/update Alice's booking
  await assertFails(bob.collection("bookings").doc("bk_1").get());
  await assertFails(
    bob.collection("bookings").doc("bk_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(500),
    })
  );

  // Filtered query succeeds, unfiltered query fails
  await assertSucceeds(
    alice.collection("bookings").where("customerId", "==", CUSTOMER_UID).get()
  );
  await assertFails(alice.collection("bookings").get());

  // Admin assigns technician
  await assertSucceeds(
    admin.collection("bookings").doc("bk_1").update({
      assignedTechnicianId: TECH_UID,
      status: "ASSIGNED",
      updatedAt: pastDate(4000),
    })
  );

  // Unassigned technician cannot access booking
  await assertFails(otherTech.collection("bookings").doc("bk_1").get());

  // Assigned tech CANNOT skip directly to COMPLETED or IN_PROGRESS
  await assertFails(
    tech.collection("bookings").doc("bk_1").update({
      status: "COMPLETED",
      completionNotes: "Skipped inspection",
      updatedAt: pastDate(3500),
    })
  );
  await assertFails(
    tech.collection("bookings").doc("bk_1").update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(3500),
    })
  );

  // Valid lifecycle progression: ASSIGNED -> INSPECTION -> QUOTE_SUBMITTED
  await assertSucceeds(
    tech.collection("bookings").doc("bk_1").update({
      status: "INSPECTION",
      updatedAt: pastDate(3000),
    })
  );

  await assertSucceeds(
    tech.collection("inspection_reports").doc("bk_1").set({
      bookingId: "bk_1",
      technicianId: TECH_UID,
      customerId: CUSTOMER_UID,
      diagnosis: "Low R32 refrigerant pressure and dirty condenser coil.",
      severity: "HIGH",
      findings: ["Low gas pressure", "Blocked outdoor fins"],
      recommendedAction: "Clean coil and refill R32 gas.",
      createdAt: pastDate(2900),
      updatedAt: pastDate(2900),
    })
  );

  // Random non-deterministic inspection report ID is rejected
  await assertFails(
    tech.collection("inspection_reports").doc("insp_random_dup").set({
      bookingId: "bk_1",
      technicianId: TECH_UID,
      customerId: CUSTOMER_UID,
      diagnosis: "Duplicate inspection spam report.",
      severity: "LOW",
      findings: ["Spam"],
      recommendedAction: "None needed.",
      createdAt: pastDate(2900),
      updatedAt: pastDate(2900),
    })
  );

  // Quote with mismatched arithmetic (subtotal != finalTotal + discountAmount) is rejected
  await assertFails(
    tech.collection("repair_quotes").doc("bk_1").set({
      bookingId: "bk_1",
      technicianId: TECH_UID,
      customerId: CUSTOMER_UID,
      lineItems: ["Coil jet cleaning - Rs 450", "R32 gas top-up - Rs 1800"],
      subtotal: 2250,
      discountAmount: 0,
      finalTotal: 1500,
      status: "PENDING",
      notes: "Tampered total",
      createdAt: pastDate(2800),
      updatedAt: pastDate(2800),
    })
  );

  // Standalone booking update to QUOTE_SUBMITTED without creating matching repair_quotes doc fails
  await assertFails(
    tech.collection("bookings").doc("bk_1").update({
      status: "QUOTE_SUBMITTED",
      quotedAmount: 9999,
      updatedAt: pastDate(2700),
    })
  );

  // Atomic batch creating quote doc with mismatched booking.quotedAmount fails
  const badQuoteBatch = tech.batch();
  badQuoteBatch.set(tech.collection("repair_quotes").doc("bk_1"), {
    bookingId: "bk_1",
    technicianId: TECH_UID,
    customerId: CUSTOMER_UID,
    lineItems: ["Coil jet cleaning - Rs 450", "R32 gas top-up - Rs 1800"],
    subtotal: 2250,
    discountAmount: 0,
    finalTotal: 2250,
    status: "PENDING",
    notes: "30-day cooling warranty included.",
    createdAt: pastDate(2800),
    updatedAt: pastDate(2800),
  });
  badQuoteBatch.update(tech.collection("bookings").doc("bk_1"), {
    status: "QUOTE_SUBMITTED",
    quotedAmount: 9999,
    updatedAt: pastDate(2700),
  });
  await assertFails(badQuoteBatch.commit());

  // Valid atomic batch creating deterministic repair_quotes/{bookingId} and updating booking
  const quoteBatch = tech.batch();
  quoteBatch.set(tech.collection("repair_quotes").doc("bk_1"), {
    bookingId: "bk_1",
    technicianId: TECH_UID,
    customerId: CUSTOMER_UID,
    lineItems: ["Coil jet cleaning - Rs 450", "R32 gas top-up - Rs 1800"],
    subtotal: 2250,
    discountAmount: 0,
    finalTotal: 2250,
    status: "PENDING",
    notes: "30-day cooling warranty included.",
    createdAt: pastDate(2800),
    updatedAt: pastDate(2800),
  });
  quoteBatch.update(tech.collection("bookings").doc("bk_1"), {
    status: "QUOTE_SUBMITTED",
    quotedAmount: 2250,
    updatedAt: pastDate(2700),
  });
  await assertSucceeds(quoteBatch.commit());

  // Technician cannot bait-and-switch quote amount after booking reached QUOTE_SUBMITTED
  await assertFails(
    tech.collection("repair_quotes").doc("bk_1").update({
      lineItems: ["Bait and switch - Rs 9500"],
      subtotal: 9500,
      discountAmount: 0,
      finalTotal: 9500,
      updatedAt: pastDate(2650),
    })
  );

  // Tech cannot jump to IN_PROGRESS before customer approves quote
  await assertFails(
    tech.collection("bookings").doc("bk_1").update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(2600),
    })
  );

  // Customer approves quote atomically (cannot tamper with finalTotal or update only one doc)
  await assertFails(
    alice.collection("repair_quotes").doc("bk_1").update({
      status: "APPROVED",
      finalTotal: 100,
      updatedAt: pastDate(2500),
    })
  );
  await assertFails(
    alice.collection("bookings").doc("bk_1").update({
      status: "CUSTOMER_APPROVED",
      updatedAt: pastDate(2400),
    })
  );
  const approveBatch = alice.batch();
  approveBatch.update(alice.collection("repair_quotes").doc("bk_1"), {
    status: "APPROVED",
    updatedAt: pastDate(2500),
  });
  approveBatch.update(alice.collection("bookings").doc("bk_1"), {
    status: "CUSTOMER_APPROVED",
    updatedAt: pastDate(2400),
  });
  await assertSucceeds(approveBatch.commit());

  // Tech completes authorized workflow
  await assertSucceeds(
    tech.collection("bookings").doc("bk_1").update({
      status: "SCHEDULED",
      updatedAt: pastDate(2200),
    })
  );
  await assertSucceeds(
    tech.collection("bookings").doc("bk_1").update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    tech.collection("bookings").doc("bk_1").update({
      status: "COMPLETED",
      completionNotes: "Coil cleaned and cooling restored to 18C vent output.",
      updatedAt: pastDate(1800),
    })
  );

  // Customer submits review & marks REVIEWED
  await assertSucceeds(
    alice.collection("reviews").doc("bk_1_" + CUSTOMER_UID).set({
      bookingId: "bk_1",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      rating: 5,
      comment: "Prompt arrival and transparent pricing.",
      createdAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    alice.collection("bookings").doc("bk_1").update({
      status: "REVIEWED",
      updatedAt: pastDate(1400),
    })
  );
});

test("Fixed-price package allows ASSIGNED -> SCHEDULED without quote approval", async () => {
  await seedCatalog();
  await seedVerifiedTech();
  const ts = pastDate(8000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("society_memberships").doc(CUSTOMER_UID + "_soc_vazirabad").set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "B",
      flatNumber: "104",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    });
    await ctx.firestore().collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Resident",
      email: "alice@example.com",
      phone: "+919876543210",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Customer cannot fabricate discountPercent without an unlocked matching campaign
  await assertFails(
    alice.collection("bookings").doc("bk_tamper_disc").set({
      bookingCode: "FB-2026-0099",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 2 PM",
      issueSummary: "Attempting fake discount without campaign",
      discountPercent: 50,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const fixedId = "camp_ac_summer_" + CUSTOMER_UID;

  // Seed participant doc first so ONLY participantCount < minParticipants fails on fixedId
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("group_booking_participants").doc(fixedId).set({
      campaignId: "camp_ac_summer",
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
      createdAt: ts,
    });
  });

  // Campaign has participantCount=4 < minParticipants=5, so discountPercent=20 is denied while discountPercent=0 succeeds
  await assertFails(
    alice.collection("bookings").doc(fixedId).set({
      bookingCode: "FB-2026-0098",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      campaignId: "camp_ac_summer",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 2 PM",
      issueSummary: "Attempting discount before campaign unlocked",
      discountPercent: 20,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Allowed twin: same campaign with discountPercent=0 succeeds before unlock
  await assertSucceeds(
    alice.collection("bookings").doc("bk_early_full").set({
      bookingCode: "FB-2026-0095",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      campaignId: "camp_ac_summer",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 2 PM",
      issueSummary: "Full price booking before campaign unlocked",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unlock campaign and remove participant doc so ONLY missing participation fails on fixedId
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("group_booking_campaigns").doc("camp_ac_summer").update({
      participantCount: 5,
    });
    await ctx.firestore().collection("group_booking_participants").doc(fixedId).delete();
  });

  await assertFails(
    alice.collection("bookings").doc(fixedId).set({
      bookingCode: "FB-2026-0097",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      campaignId: "camp_ac_summer",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 2 PM",
      issueSummary: "Discount without joining campaign",
      discountPercent: 20,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Re-seed participant doc so matching discount booking twin on fixedId succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("group_booking_participants").doc(fixedId).set({
      campaignId: "camp_ac_summer",
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
      createdAt: ts,
    });
  });

  // Tampering requiresQuoteApproval flag on fixed-price package is rejected
  await assertFails(
    alice.collection("bookings").doc("bk_bad_pkg_flag").set({
      bookingCode: "FB-2026-0096",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 2 PM",
      issueSummary: "Flipping requiresQuoteApproval flag",
      discountPercent: 0,
      requiresQuoteApproval: true,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("bookings").doc(fixedId).set({
      bookingCode: "FB-2026-0002",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      campaignId: "camp_ac_summer",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 2 PM",
      issueSummary: "Routine seasonal foam jet servicing",
      discountPercent: 20,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    admin.collection("bookings").doc(fixedId).update({
      assignedTechnicianId: TECH_UID,
      status: "ASSIGNED",
      updatedAt: pastDate(5000),
    })
  );

  await assertSucceeds(
    tech.collection("bookings").doc(fixedId).update({
      status: "SCHEDULED",
      updatedAt: pastDate(4000),
    })
  );
});

test("Payments reject customer self-verification and AuditLogs are append-only", async () => {
  await seedCatalog();
  const ts = pastDate(6000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("bookings").doc("bk_pay").set({
      bookingCode: "FB-2026-0003",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "C-201",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      assignedTechnicianId: TECH_UID,
      status: "COMPLETED",
      preferredSlot: "Friday 11 AM",
      issueSummary: "Foam wash package booking",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Customer cannot create VERIFIED payment directly (all other preconditions supplied)
  const verifiedPayBatch = alice.batch();
  verifiedPayBatch.set(alice.collection("payments").doc("bk_pay"), {
    bookingId: "bk_pay",
    customerId: CUSTOMER_UID,
    technicianId: TECH_UID,
    amount: 599,
    commissionAmount: 0,
    mode: "UPI_REF",
    referenceCode: "UTR_VERIFY1",
    status: "VERIFIED",
    createdAt: ts,
    updatedAt: ts,
  });
  verifiedPayBatch.set(alice.collection("upi_references").doc("UTR_VERIFY1"), {
    bookingId: "bk_pay",
    claimedBy: CUSTOMER_UID,
    createdAt: ts,
  });
  await assertFails(verifiedPayBatch.commit());

  // Customer cannot underpay (e.g. Rs 1 on a Rs 599 fixed-price package; all other preconditions supplied)
  const underpayBatch = alice.batch();
  underpayBatch.set(alice.collection("payments").doc("bk_pay"), {
    bookingId: "bk_pay",
    customerId: CUSTOMER_UID,
    technicianId: TECH_UID,
    amount: 1,
    commissionAmount: 0,
    mode: "UPI_REF",
    referenceCode: "UTR_UNDER1",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });
  underpayBatch.set(alice.collection("upi_references").doc("UTR_UNDER1"), {
    bookingId: "bk_pay",
    claimedBy: CUSTOMER_UID,
    createdAt: ts,
  });
  await assertFails(underpayBatch.commit());

  // Customer cannot misattribute payment to a different technician (all other preconditions supplied)
  const badTechPayBatch = alice.batch();
  badTechPayBatch.set(alice.collection("payments").doc("bk_pay"), {
    bookingId: "bk_pay",
    customerId: CUSTOMER_UID,
    technicianId: OTHER_TECH_UID,
    amount: 599,
    commissionAmount: 0,
    mode: "UPI_REF",
    referenceCode: "UTR_BADTECH1",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });
  badTechPayBatch.set(alice.collection("upi_references").doc("UTR_BADTECH1"), {
    bookingId: "bk_pay",
    claimedBy: CUSTOMER_UID,
    createdAt: ts,
  });
  await assertFails(badTechPayBatch.commit());

  // Valid PENDING payment record with commissionAmount=0 (computed by Admin on verification)
  const payBatch6 = alice.batch();
  payBatch6.set(alice.collection("payments").doc("bk_pay"), {
    bookingId: "bk_pay",
    customerId: CUSTOMER_UID,
    technicianId: TECH_UID,
    amount: 599,
    commissionAmount: 0,
    mode: "UPI_REF",
    referenceCode: "UTR12345",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });
  payBatch6.set(alice.collection("upi_references").doc("UTR12345"), {
    bookingId: "bk_pay",
    claimedBy: CUSTOMER_UID,
    createdAt: ts,
  });
  await assertSucceeds(payBatch6.commit());

  // Customer cannot self-verify
  await assertFails(
    alice.collection("payments").doc("bk_pay").update({
      status: "VERIFIED",
      updatedAt: pastDate(1000),
    })
  );

  // Admin verifies payment and computes platform commission
  await assertSucceeds(
    admin.collection("payments").doc("bk_pay").update({
      status: "VERIFIED",
      commissionAmount: 89.85,
      updatedAt: pastDate(900),
    })
  );

  // Audit log append-only
  await assertSucceeds(
    alice.collection("audit_logs").doc("log_1").set({
      actorUid: CUSTOMER_UID,
      actorRole: "CUSTOMER",
      action: "BOOKING_CREATED",
      entityType: "Booking",
      entityId: "bk_pay",
      newState: "REQUESTED",
      summary: "Created booking FB-2026-0003",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(alice.collection("audit_logs").doc("log_1").get());
  await assertFails(
    alice.collection("audit_logs").doc("log_1").update({ summary: "tampered" })
  );
  await assertSucceeds(admin.collection("audit_logs").doc("log_1").get());
});

test("Group booking campaign allows +1 participant increment and blocks tampering", async () => {
  await seedCatalog();
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  await assertFails(
    alice.collection("group_booking_campaigns").doc("camp_ac_summer").update({
      participantCount: 100,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    alice.collection("group_booking_campaigns").doc("camp_ac_summer").update({
      discountPercent: 50,
      updatedAt: pastDate(1000),
    })
  );

  // Standalone +1 without creating participant doc MUST fail
  await assertFails(
    alice.collection("group_booking_campaigns").doc("camp_ac_summer").update({
      participantCount: 5,
      updatedAt: pastDate(1000),
    })
  );

  // Non-member of soc_vazirabad cannot join campaign
  const nonMemberJoin = alice.batch();
  nonMemberJoin.set(
    alice.collection("group_booking_participants").doc("camp_ac_summer_" + CUSTOMER_UID),
    {
      campaignId: "camp_ac_summer",
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      createdAt: pastDate(1000),
    }
  );
  nonMemberJoin.update(alice.collection("group_booking_campaigns").doc("camp_ac_summer"), {
    participantCount: 5,
    updatedAt: pastDate(1000),
  });
  await assertFails(nonMemberJoin.commit());

  // Add society membership for Alice
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("society_memberships").doc(CUSTOMER_UID + "_soc_vazirabad").set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "402",
      status: "VERIFIED",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  // Atomic batch creating participant doc and incrementing +1 succeeds
  const joinBatch = alice.batch();
  joinBatch.set(
    alice.collection("group_booking_participants").doc("camp_ac_summer_" + CUSTOMER_UID),
    {
      campaignId: "camp_ac_summer",
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      createdAt: pastDate(1000),
    }
  );
  joinBatch.update(alice.collection("group_booking_campaigns").doc("camp_ac_summer"), {
    participantCount: 5,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(joinBatch.commit());

  // Standalone participant deletion without decrementing campaign count MUST fail
  await assertFails(
    alice.collection("group_booking_participants").doc("camp_ac_summer_" + CUSTOMER_UID).delete()
  );

  // Atomic batch leaving campaign and decrementing -1 succeeds
  const leaveBatch = alice.batch();
  leaveBatch.delete(
    alice.collection("group_booking_participants").doc("camp_ac_summer_" + CUSTOMER_UID)
  );
  leaveBatch.update(alice.collection("group_booking_campaigns").doc("camp_ac_summer"), {
    participantCount: 4,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(leaveBatch.commit());
});

test("Assigned technician can query own payments while other technician is denied", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("payments").doc("pay_tech_1").set({
      bookingId: "bk_tech_1",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 1200,
      commissionAmount: 180,
      mode: "UPI_REF",
      referenceCode: "UTR998877",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const tech = testEnv.authenticatedContext(TECH_UID).firestore();
  const otherTech = testEnv.authenticatedContext(OTHER_TECH_UID).firestore();

  const listSnap = await assertSucceeds(
    tech.collection("payments").where("technicianId", "==", TECH_UID).get()
  );
  if (listSnap.size !== 1) {
    throw new Error(`Expected 1 technician payment, got ${listSnap.size}`);
  }
  await assertFails(otherTech.collection("payments").doc("pay_tech_1").get());
  await assertFails(
    otherTech.collection("payments").where("technicianId", "==", TECH_UID).get()
  );
});

test("Hardened rules block notification spoofing, audit forgery, review/complaint misattribution, and post-inspection edits", async () => {
  await seedCatalog();
  await seedVerifiedTech();
  const ts = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("bookings").doc("bk_sec").set({
      bookingCode: "FB-2026-8888",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "D-301",
      categoryId: "cat_ac",
      packageId: "pkg_ac_inspect",
      assignedTechnicianId: TECH_UID,
      status: "COMPLETED",
      preferredSlot: "Monday 10 AM",
      issueSummary: "AC inspection completed",
      discountPercent: 10,
      requiresQuoteApproval: true,
      quotedAmount: 1800,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("inspection_reports").doc("insp_sec").set({
      bookingId: "bk_sec",
      technicianId: TECH_UID,
      customerId: CUSTOMER_UID,
      diagnosis: "Original diagnosis before completion.",
      severity: "LOW",
      findings: ["Initial finding"],
      recommendedAction: "Clean outdoor condenser.",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("technician_profiles").doc(TECH_UID).set({
      userId: TECH_UID,
      displayName: "Rajesh Tech",
      specializations: ["AC"],
      experienceYears: 5,
      verified: true,
      available: true,
      ratingAvg: 4.8,
      completedJobs: 12,
      commissionPercent: 15,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();

  // Notification to arbitrary unrelated victim using Alice's bookingId is denied
  await assertFails(
    alice.collection("notifications").doc("notif_spoof").set({
      recipientId: OTHER_CUSTOMER_UID,
      title: "Fake Alert",
      message: "You owe money",
      type: "BOOKING",
      bookingId: "bk_sec",
      read: false,
      createdAt: ts,
    })
  );

  // B1 expected flip: free-text notification to the booking's assigned technician is now denied
  await assertFails(
    alice.collection("notifications").doc("notif_ok").set({
      recipientId: TECH_UID,
      title: "Customer Note",
      message: "Thanks for completing the job.",
      type: "BOOKING",
      bookingId: "bk_sec",
      read: false,
      createdAt: ts,
    })
  );

  // Template twin: tech sending exact COMPLETED status template for bk_sec is allowed
  await assertSucceeds(
    tech.collection("notifications").doc("notif_ok_tpl").set({
      recipientId: CUSTOMER_UID,
      title: "FB-2026-8888: Completed",
      message: "Your booking status updated to Completed.",
      type: "STATUS",
      bookingId: "bk_sec",
      read: false,
      createdAt: ts,
    })
  );

  // Customer cannot forge ADMIN audit logs or unknown actions
  await assertFails(
    alice.collection("audit_logs").doc("log_forged").set({
      actorUid: CUSTOMER_UID,
      actorRole: "ADMIN",
      action: "PAYMENT_STATUS",
      entityType: "Payment",
      entityId: "bk_sec",
      summary: "Forged admin verification",
      createdAt: ts,
    })
  );

  // Review misattribution to wrong technician is denied
  await assertFails(
    alice.collection("reviews").doc("bk_sec_" + CUSTOMER_UID).set({
      bookingId: "bk_sec",
      customerId: CUSTOMER_UID,
      technicianId: OTHER_TECH_UID,
      rating: 1,
      comment: "Wrong tech sabotage",
      createdAt: ts,
    })
  );

  // Complaint misattribution to wrong technician is denied (deterministic bookingId_uid ID supplied)
  await assertFails(
    alice.collection("complaints").doc("bk_sec_" + CUSTOMER_UID).set({
      bookingId: "bk_sec",
      customerId: CUSTOMER_UID,
      technicianId: OTHER_TECH_UID,
      category: "Delay",
      description: "Blaming unrelated technician",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Allowed twin: complaint with matching assigned technician succeeds
  await assertSucceeds(
    alice.collection("complaints").doc("bk_sec_" + CUSTOMER_UID).set({
      bookingId: "bk_sec",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      category: "Delay",
      description: "Complaint attributed to assigned tech",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Technician cannot rewrite inspection report after booking left INSPECTION
  await assertFails(
    tech.collection("inspection_reports").doc("insp_sec").update({
      diagnosis: "Rewritten after job completed",
      updatedAt: pastDate(500),
    })
  );

  // Payment with non-zero customer-supplied commission is denied (with atomic upi_references claim supplied)
  const commPayBatch9 = alice.batch();
  commPayBatch9.set(alice.collection("payments").doc("bk_sec"), {
    bookingId: "bk_sec",
    customerId: CUSTOMER_UID,
    technicianId: TECH_UID,
    amount: 1800,
    commissionAmount: 270,
    mode: "UPI_REF",
    referenceCode: "UTR998877_COMM",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });
  commPayBatch9.set(alice.collection("upi_references").doc("UTR998877_COMM"), {
    bookingId: "bk_sec",
    claimedBy: CUSTOMER_UID,
    createdAt: ts,
  });
  await assertFails(commPayBatch9.commit());

  // Payment matching quotedAmount (1800) with commissionAmount=0 succeeds
  const payBatch9 = alice.batch();
  payBatch9.set(alice.collection("payments").doc("bk_sec"), {
    bookingId: "bk_sec",
    customerId: CUSTOMER_UID,
    technicianId: TECH_UID,
    amount: 1800,
    commissionAmount: 0,
    mode: "UPI_REF",
    referenceCode: "UTR998877",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });
  payBatch9.set(alice.collection("upi_references").doc("UTR998877"), {
    bookingId: "bk_sec",
    claimedBy: CUSTOMER_UID,
    createdAt: ts,
  });
  await assertSucceeds(payBatch9.commit());
});

test("Technician profiles hide internal commissionPercent from customers and other techs; admins collection grants/revokes role", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();
  const otherTech = testEnv.authenticatedContext(OTHER_TECH_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const secondAdminUid = "admin_backup";
  const secondAdmin = testEnv.authenticatedContext(secondAdminUid).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("technician_profiles").doc(TECH_UID).set({
      userId: TECH_UID,
      displayName: "Rajesh Tech",
      specializations: ["AC"],
      experienceYears: 5,
      verified: true,
      available: true,
      ratingAvg: 4.8,
      completedJobs: 12,
      commissionPercent: 18,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Customers and other techs cannot read Rajesh's commissionPercent
  await assertFails(alice.collection("technician_profiles").get());
  await assertFails(alice.collection("technician_profiles").doc(TECH_UID).get());
  await assertFails(otherTech.collection("technician_profiles").doc(TECH_UID).get());
  await assertFails(otherTech.collection("technician_profiles").get());

  // Rajesh can read his own profile, and Admin can list all
  await assertSucceeds(tech.collection("technician_profiles").doc(TECH_UID).get());
  await assertSucceeds(
    tech.collection("technician_profiles").where("userId", "==", TECH_UID).get()
  );
  await assertSucceeds(admin.collection("technician_profiles").get());

  // Non-admin cannot self-grant /admins/{uid}
  await assertFails(
    alice.collection("admins").doc(CUSTOMER_UID).set({
      grantedByUid: CUSTOMER_UID,
      createdAt: ts,
    })
  );

  // Bootstrap admin grants backup admin, who gains admin access; revoking removes it
  await assertSucceeds(
    admin.collection("admins").doc(secondAdminUid).set({
      grantedByUid: ADMIN_UID,
      createdAt: ts,
    })
  );
  await assertSucceeds(secondAdmin.collection("societies").doc("soc_backup").set({
    name: "Backup Test Society",
    area: "Vazirabad",
    city: "Nanded",
    state: "Maharashtra",
    pincode: "431601",
    totalFlats: 40,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(admin.collection("admins").doc(secondAdminUid).delete());
  await assertFails(secondAdmin.collection("societies").doc("soc_revoked").set({
    name: "Revoked Test Society",
    area: "Vazirabad",
    city: "Nanded",
    state: "Maharashtra",
    pincode: "431601",
    totalFlats: 40,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  }));

  // COMPLETED campaign blocks new discounted booking
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("group_booking_campaigns").doc("camp_ac_summer").update({
      participantCount: 5,
      status: "COMPLETED",
    });
    await db.collection("society_memberships").doc(CUSTOMER_UID + "_soc_vazirabad").set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "101",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("group_booking_participants").doc("camp_ac_summer_" + CUSTOMER_UID).set({
      campaignId: "camp_ac_summer",
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-101",
      createdAt: ts,
    });
    await db.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Resident",
      email: "alice@example.com",
      phone: "+919876543210",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  const closedCampBkId = "camp_ac_summer_" + CUSTOMER_UID;
  const campPayload = (code) => ({
    bookingCode: code,
    customerId: CUSTOMER_UID,
    societyId: "soc_vazirabad",
    flatNumber: "A-101",
    customerPhone: "+919876543210",
    categoryId: "cat_ac",
    packageId: "pkg_ac_foam",
    campaignId: "camp_ac_summer",
    status: "REQUESTED",
    preferredSlot: "Tomorrow 10 AM",
    issueSummary: "Trying discount on completed campaign",
    discountPercent: 20,
    requiresQuoteApproval: false,
    paymentStatus: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertFails(
    alice.collection("bookings").doc(closedCampBkId).set(campPayload("FB-2026-9991"))
  );
  // Allowed twin: same booking ID succeeds when campaign status is OPEN
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("group_booking_campaigns").doc("camp_ac_summer").update({
      status: "OPEN",
    });
  });
  await assertSucceeds(
    alice.collection("bookings").doc(closedCampBkId).set(campPayload("FB-2026-9992"))
  );
});

test("Deterministic complaint IDs block spam and activeSocietyId must reference a real society", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Kulkarni",
      email: "alice@example.com",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bookings").doc("bk_comp").set({
      bookingCode: "FB-2026-7777",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-202",
      categoryId: "cat_ac",
      packageId: "pkg_ac_inspect",
      assignedTechnicianId: TECH_UID,
      status: "COMPLETED",
      preferredSlot: "Sunday 11 AM",
      issueSummary: "AC service completed",
      discountPercent: 0,
      requiresQuoteApproval: true,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Arbitrary non-existent activeSocietyId is rejected
  await assertFails(
    alice.collection("users").doc(CUSTOMER_UID).update({
      activeSocietyId: "soc_nonexistent",
      updatedAt: pastDate(1000),
    })
  );

  // Real activeSocietyId succeeds
  await assertSucceeds(
    alice.collection("users").doc(CUSTOMER_UID).update({
      activeSocietyId: "soc_vazirabad",
      updatedAt: pastDate(900),
    })
  );

  // Random complaint ID (even with valid tech) is rejected to prevent spam
  await assertFails(
    alice.collection("complaints").doc("comp_spam_1").set({
      bookingId: "bk_comp",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      category: "Delay",
      description: "Spam complaint with random ID",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Deterministic bookingId_uid complaint succeeds once
  const detId = "bk_comp_" + CUSTOMER_UID;
  await assertSucceeds(
    alice.collection("complaints").doc(detId).set({
      bookingId: "bk_comp",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      category: "Delay",
      description: "Technician arrived 40 minutes late",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Overwriting/updating existing complaint by customer is rejected
  await assertFails(
    alice.collection("complaints").doc(detId).set({
      bookingId: "bk_comp",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      category: "Delay",
      description: "Attempting duplicate overwrite",
      status: "OPEN",
      createdAt: ts,
      updatedAt: pastDate(200),
    })
  );
});

test("A1: get-then-create on missing docs succeeds for entitled non-admins and denies strangers", async () => {
  await seedCatalog();
  await seedVerifiedTech();
  const ts = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("society_memberships").doc(CUSTOMER_UID + "_soc_vazirabad").set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "402",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("society_memberships").doc(CUSTOMER_UID + "_soc_vazirabad").set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "402",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bookings").doc("bk_a1_pay").set({
      bookingCode: "FB-2026-1111",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      assignedTechnicianId: TECH_UID,
      status: "COMPLETED",
      preferredSlot: "Today 10 AM",
      issueSummary: "Foam wash completed",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bookings").doc("bk_a1_insp").set({
      bookingCode: "FB-2026-2222",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      categoryId: "cat_ac",
      packageId: "pkg_ac_inspect",
      assignedTechnicianId: TECH_UID,
      status: "INSPECTION",
      preferredSlot: "Today 12 PM",
      issueSummary: "Needs cooling inspection",
      discountPercent: 0,
      requiresQuoteApproval: true,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bob = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();
  const otherTech = testEnv.authenticatedContext(OTHER_TECH_UID).firestore();

  // 1. payments: Alice reads missing doc then creates; Bob/otherTech denied
  await assertFails(bob.collection("payments").doc("bk_a1_pay").get());
  await assertFails(otherTech.collection("payments").doc("bk_a1_pay").get());
  const paySnap = await assertSucceeds(alice.collection("payments").doc("bk_a1_pay").get());
  if (paySnap.exists) throw new Error("Expected missing payment doc");
  await assertSucceeds(alice.collection("payments").doc("bk_a1_pay").set({
    bookingId: "bk_a1_pay",
    customerId: CUSTOMER_UID,
    technicianId: TECH_UID,
    amount: 599,
    commissionAmount: 0,
    mode: "CASH",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  }));

  // 2. complaints: Alice reads missing deterministic doc then creates; Bob denied on both Alice's ID and his own
  const aliceCompId = "bk_a1_pay_" + CUSTOMER_UID;
  const bobCompId = "bk_a1_pay_" + OTHER_CUSTOMER_UID;
  await assertFails(bob.collection("complaints").doc(aliceCompId).get());
  await assertFails(bob.collection("complaints").doc(bobCompId).get());
  const compSnap = await assertSucceeds(alice.collection("complaints").doc(aliceCompId).get());
  if (compSnap.exists) throw new Error("Expected missing complaint doc");
  await assertSucceeds(alice.collection("complaints").doc(aliceCompId).set({
    bookingId: "bk_a1_pay",
    customerId: CUSTOMER_UID,
    technicianId: TECH_UID,
    category: "Delay",
    description: "Arrived late for the slot",
    status: "OPEN",
    createdAt: ts,
    updatedAt: ts,
  }));

  // 3. inspection_reports: assigned tech reads missing doc then creates; otherTech and Bob denied
  await assertFails(otherTech.collection("inspection_reports").doc("bk_a1_insp").get());
  await assertFails(bob.collection("inspection_reports").doc("bk_a1_insp").get());
  const inspSnap = await assertSucceeds(tech.collection("inspection_reports").doc("bk_a1_insp").get());
  if (inspSnap.exists) throw new Error("Expected missing inspection report doc");
  await assertSucceeds(tech.collection("inspection_reports").doc("bk_a1_insp").set({
    bookingId: "bk_a1_insp",
    technicianId: TECH_UID,
    customerId: CUSTOMER_UID,
    diagnosis: "Capacitor degraded below spec.",
    severity: "MEDIUM",
    findings: ["Weak fan capacitor"],
    recommendedAction: "Replace 45uF capacitor.",
    createdAt: ts,
    updatedAt: ts,
  }));

  // 4. group_booking_participants: transaction get + create works for Alice; Bob cannot probe Alice's doc
  const alicePartId = "camp_ac_summer_" + CUSTOMER_UID;
  await assertFails(bob.collection("group_booking_participants").doc(alicePartId).get());
  await assertSucceeds(alice.runTransaction(async (tx) => {
    const campRef = alice.collection("group_booking_campaigns").doc("camp_ac_summer");
    const partRef = alice.collection("group_booking_participants").doc(alicePartId);
    const campSnap = await tx.get(campRef);
    const partSnap = await tx.get(partRef);
    if (!campSnap.exists || partSnap.exists) throw new Error("Unexpected transaction state");
    tx.set(partRef, {
      campaignId: "camp_ac_summer",
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      createdAt: ts,
    });
    tx.update(campRef, {
      participantCount: campSnap.data().participantCount + 1,
      updatedAt: pastDate(500),
    });
  }));
});

test("A2: changing wing or flat resets VERIFIED membership to PENDING and re-save preserves createdAt", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  const memId = CUSTOMER_UID + "_soc_vazirabad";
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bob = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();

  // Stranger cannot probe Alice's missing membership
  await assertFails(bob.collection("society_memberships").doc(memId).get());

  // Seed VERIFIED membership for Alice
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("society_memberships").doc(memId).set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "402",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // VERIFIED resident CANNOT change flat/wing while staying VERIFIED
  await assertFails(
    alice.collection("society_memberships").doc(memId).update({
      wing: "B",
      flatNumber: "909",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    alice.collection("society_memberships").doc(memId).update({
      wing: "B",
      flatNumber: "909",
      status: "VERIFIED",
      updatedAt: pastDate(1000),
    })
  );

  // Resident CAN change flat/wing if resetting status to PENDING (preserving createdAt)
  await assertSucceeds(
    alice.collection("society_memberships").doc(memId).update({
      wing: "B",
      flatNumber: "909",
      status: "PENDING",
      updatedAt: pastDate(900),
    })
  );

  // Resident CANNOT self-verify back to VERIFIED
  await assertFails(
    alice.collection("society_memberships").doc(memId).update({
      status: "VERIFIED",
      updatedAt: pastDate(500),
    })
  );
});

test("B1: non-admin notifications require fixed templates and valid bookingCode", async () => {
  await seedCatalog();
  await seedVerifiedTech();
  const ts = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("society_memberships").doc(CUSTOMER_UID + "_soc_vazirabad").set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "402",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Resident",
      email: "alice@example.com",
      phone: "+919876543210",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    });
    const baseBooking = {
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      categoryId: "cat_ac",
      packageId: "pkg_ac_inspect",
      assignedTechnicianId: TECH_UID,
      preferredSlot: "Today 10 AM",
      issueSummary: "AC cooling issue check",
      discountPercent: 0,
      requiresQuoteApproval: true,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    };
    await db.collection("bookings").doc("bk_b1_insp").set({
      ...baseBooking,
      bookingCode: "FB-2026-310001",
      status: "INSPECTION",
    });
    await db.collection("bookings").doc("bk_b1_quote").set({
      ...baseBooking,
      bookingCode: "FB-2026-310002",
      status: "QUOTE_SUBMITTED",
      quotedAmount: 1250.5,
    });
    await db.collection("bookings").doc("bk_b1_appr").set({
      ...baseBooking,
      bookingCode: "FB-2026-310003",
      status: "CUSTOMER_APPROVED",
      quotedAmount: 900,
    });
    await db.collection("bookings").doc("bk_b1_rej").set({
      ...baseBooking,
      bookingCode: "FB-2026-310004",
      status: "REJECTED",
      quotedAmount: 900,
    });
    await db.collection("bookings").doc("bk_b1_prog").set({
      ...baseBooking,
      bookingCode: "FB-2026-310005",
      status: "IN_PROGRESS",
      quotedAmount: 900,
    });
    await db.collection("bookings").doc("bk_b1_noinsp").set({
      ...baseBooking,
      bookingCode: "FB-2026-310006",
      status: "INSPECTION",
    });
    await db.collection("inspection_reports").doc("bk_b1_insp").set({
      bookingId: "bk_b1_insp",
      technicianId: TECH_UID,
      customerId: CUSTOMER_UID,
      diagnosis: "Low refrigerant pressure detected.",
      severity: "MEDIUM",
      findings: ["Minor leak"],
      recommendedAction: "Seal joint and top up gas.",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bob = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();

  // 1. bookingCode format restriction on create (attack vs twin)
  await assertFails(
    alice.collection("bookings").doc("bk_b1_badcode").set({
      bookingCode: "Pay 2000 to x@upi",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 10 AM",
      issueSummary: "Regular foam wash service",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("bookings").doc("bk_b1_goodcode").set({
      bookingCode: "FB-2026-123456",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 10 AM",
      issueSummary: "Regular foam wash service",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Phishing text denied both ways
  await assertFails(
    tech.collection("notifications").doc("n_phish_t2c").set({
      recipientId: CUSTOMER_UID,
      title: "Urgent Payment",
      message: "Pay 2000 to x@upi",
      type: "QUOTE",
      bookingId: "bk_b1_quote",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(
    alice.collection("notifications").doc("n_phish_c2t").set({
      recipientId: TECH_UID,
      title: "Urgent Payment",
      message: "Pay 2000 to x@upi",
      type: "BOOKING",
      bookingId: "bk_b1_quote",
      read: false,
      createdAt: ts,
    })
  );

  // 3. Customer self booking confirmation allowed
  await assertSucceeds(
    alice.collection("notifications").doc("n_self_ok").set({
      recipientId: CUSTOMER_UID,
      title: "Booking Confirmed (FB-2026-123456)",
      message: "Your request is received. A verified Nanded technician will be assigned shortly.",
      type: "BOOKING",
      bookingId: "bk_b1_goodcode",
      read: false,
      createdAt: ts,
    })
  );

  // 4. Tech STATUS notification template (allowed twin vs wrong status)
  await assertSucceeds(
    tech.collection("notifications").doc("n_status_ok").set({
      recipientId: CUSTOMER_UID,
      title: "FB-2026-310005: In Progress",
      message: "Your booking status updated to In Progress.",
      type: "STATUS",
      bookingId: "bk_b1_prog",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(
    tech.collection("notifications").doc("n_status_mismatch").set({
      recipientId: CUSTOMER_UID,
      title: "FB-2026-310005: Completed",
      message: "Your booking status updated to Completed.",
      type: "STATUS",
      bookingId: "bk_b1_prog",
      read: false,
      createdAt: ts,
    })
  );

  // 5. Tech INSPECTION template (with report allowed, without report denied)
  await assertSucceeds(
    tech.collection("notifications").doc("n_insp_ok").set({
      recipientId: CUSTOMER_UID,
      title: "Inspection Complete",
      message: "Report added for FB-2026-310001. Review findings before repair.",
      type: "INSPECTION",
      bookingId: "bk_b1_insp",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(
    tech.collection("notifications").doc("n_insp_missing").set({
      recipientId: CUSTOMER_UID,
      title: "Inspection Complete",
      message: "Report added for FB-2026-310006. Review findings before repair.",
      type: "INSPECTION",
      bookingId: "bk_b1_noinsp",
      read: false,
      createdAt: ts,
    })
  );

  // 6. Tech QUOTE template (rounded INR matches live quotedAmount; wrong amount denied)
  await assertSucceeds(
    tech.collection("notifications").doc("n_quote_ok").set({
      recipientId: CUSTOMER_UID,
      title: "Repair Quote Ready",
      message: "Approve quote of ₹1251 for FB-2026-310002.",
      type: "QUOTE",
      bookingId: "bk_b1_quote",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(
    tech.collection("notifications").doc("n_quote_wrong").set({
      recipientId: CUSTOMER_UID,
      title: "Repair Quote Ready",
      message: "Approve quote of ₹9999 for FB-2026-310002.",
      type: "QUOTE",
      bookingId: "bk_b1_quote",
      read: false,
      createdAt: ts,
    })
  );

  // 7. Customer QUOTE response templates (Approved/Rejected match live status; impersonation/mismatch denied)
  await assertSucceeds(
    alice.collection("notifications").doc("n_appr_ok").set({
      recipientId: TECH_UID,
      title: "Quote Approved",
      message: "Customer approved your quote on FB-2026-310003.",
      type: "QUOTE",
      bookingId: "bk_b1_appr",
      read: false,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("notifications").doc("n_rej_ok").set({
      recipientId: TECH_UID,
      title: "Quote Rejected",
      message: "Customer rejected your quote on FB-2026-310004.",
      type: "QUOTE",
      bookingId: "bk_b1_rej",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(
    alice.collection("notifications").doc("n_appr_wrong").set({
      recipientId: TECH_UID,
      title: "Quote Approved",
      message: "Customer approved your quote on FB-2026-310004.",
      type: "QUOTE",
      bookingId: "bk_b1_rej",
      read: false,
      createdAt: ts,
    })
  );
  // Stranger cannot send even a valid template
  await assertFails(
    bob.collection("notifications").doc("n_stranger_tpl").set({
      recipientId: TECH_UID,
      title: "Quote Approved",
      message: "Customer approved your quote on FB-2026-310003.",
      type: "QUOTE",
      bookingId: "bk_b1_appr",
      read: false,
      createdAt: ts,
    })
  );
});

test("B2: bookings and drive joins require VERIFIED membership and matching flat", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const memId = CUSTOMER_UID + "_soc_vazirabad";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Resident",
      email: "alice@example.com",
      phone: "+919876543210",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const makeBooking = (id, flat) =>
    alice.collection("bookings").doc(id).set({
      bookingCode: "FB-2026-410001",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: flat,
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 10 AM",
      issueSummary: "Regular foam wash service",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });

  const tryJoin = async (flat, nextCount) => {
    const batch = alice.batch();
    batch.set(
      alice.collection("group_booking_participants").doc("camp_ac_summer_" + CUSTOMER_UID),
      {
        campaignId: "camp_ac_summer",
        userId: CUSTOMER_UID,
        societyId: "soc_vazirabad",
        flatNumber: flat,
        createdAt: pastDate(1000),
      }
    );
    batch.update(alice.collection("group_booking_campaigns").doc("camp_ac_summer"), {
      participantCount: nextCount,
      updatedAt: pastDate(1000),
    });
    return batch.commit();
  };

  // 1. No membership -> denied
  await assertFails(makeBooking("bk_b2_none", "A-402"));
  await assertFails(tryJoin("A-402", 5));

  // 2. PENDING membership -> denied
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("society_memberships").doc(memId).set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "402",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  await assertFails(makeBooking("bk_b2_pending", "A-402"));
  await assertFails(tryJoin("A-402", 5));

  // 3. VERIFIED membership -> wrong flat denied, matching flat allowed
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("society_memberships").doc(memId).update({
      status: "VERIFIED",
    });
  });
  await assertFails(makeBooking("bk_b2_wrong_flat", "B-999"));
  await assertFails(tryJoin("B-999", 5));

  await assertSucceeds(makeBooking("bk_b2_ok", "A-402"));
  await assertSucceeds(tryJoin("A-402", 5));
});

test("B3: discounted booking requires campaignId_uid and blocks leaving drive", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bob = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const campId = "camp_ac_summer";
  const partId = campId + "_" + CUSTOMER_UID;
  const fixedBookingId = campId + "_" + CUSTOMER_UID;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("society_memberships").doc(CUSTOMER_UID + "_soc_vazirabad").set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "402",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("group_booking_campaigns").doc(campId).update({
      participantCount: 5,
      status: "OPEN",
    });
    await db.collection("group_booking_participants").doc(partId).set({
      campaignId: campId,
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      createdAt: ts,
    });
    await db.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Resident",
      email: "alice@example.com",
      phone: "+919876543210",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const discountedPayload = (code) => ({
    bookingCode: code,
    customerId: CUSTOMER_UID,
    societyId: "soc_vazirabad",
    flatNumber: "A-402",
    customerPhone: "+919876543210",
    categoryId: "cat_ac",
    packageId: "pkg_ac_foam",
    campaignId: campId,
    status: "REQUESTED",
    preferredSlot: "Tomorrow 10 AM",
    issueSummary: "Group discounted AC foam wash",
    discountPercent: 20,
    requiresQuoteApproval: false,
    paymentStatus: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });

  // Stranger cannot probe Alice's missing discounted booking
  await assertFails(bob.collection("bookings").doc(fixedBookingId).get());

  // Wrong doc ID for discounted booking is denied
  await assertFails(alice.collection("bookings").doc("bk_b3_random").set(discountedPayload("FB-2026-510001")));

  // Deterministic campaignId_uid succeeds
  const missingSnap = await assertSucceeds(alice.collection("bookings").doc(fixedBookingId).get());
  if (missingSnap.exists) throw new Error("Expected missing booking doc");
  await assertSucceeds(alice.collection("bookings").doc(fixedBookingId).set(discountedPayload("FB-2026-510002")));

  // Second discounted booking (same ID or different ID) is denied
  await assertFails(alice.collection("bookings").doc(fixedBookingId).set(discountedPayload("FB-2026-510003")));
  await assertFails(alice.collection("bookings").doc("bk_b3_second").set(discountedPayload("FB-2026-510004")));

  // Leaving drive while discounted booking exists is denied
  const leaveBatch = alice.batch();
  leaveBatch.delete(alice.collection("group_booking_participants").doc(partId));
  leaveBatch.update(alice.collection("group_booking_campaigns").doc(campId), {
    participantCount: 4,
    updatedAt: pastDate(1000),
  });
  await assertFails(leaveBatch.commit());

  // Twin: non-discounted booking with random ID is still allowed
  await assertSucceeds(
    alice.collection("bookings").doc("bk_b3_fullprice").set({
      ...discountedPayload("FB-2026-510005"),
      discountPercent: 0,
    })
  );

  // Same-batch attack: create discounted booking AND delete participant in one atomic batch
  const camp2 = "camp_b3_race";
  const part2 = camp2 + "_" + CUSTOMER_UID;
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("group_booking_campaigns").doc(camp2).set({
      societyId: "soc_vazirabad",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      title: "Race Test Drive",
      description: "Testing same-batch book and leave",
      minParticipants: 2,
      targetParticipants: 10,
      discountPercent: 15,
      participantCount: 2,
      deadlineLabel: "This week",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("group_booking_participants").doc(part2).set({
      campaignId: camp2,
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      createdAt: ts,
    });
  });
  const raceBatch = alice.batch();
  raceBatch.set(alice.collection("bookings").doc(part2), {
    ...discountedPayload("FB-2026-510006"),
    campaignId: camp2,
    discountPercent: 15,
  });
  raceBatch.delete(alice.collection("group_booking_participants").doc(part2));
  raceBatch.update(alice.collection("group_booking_campaigns").doc(camp2), {
    participantCount: 1,
    updatedAt: pastDate(900),
  });
  await assertFails(raceBatch.commit());
});

test("B4: only verified TECHNICIAN can be assigned, read address, or update job; demotion unverifies", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();
  const otherTech = testEnv.authenticatedContext(OTHER_TECH_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(TECH_UID).set({
      userId: TECH_UID,
      displayName: "Rajesh Tech",
      email: "rajesh@flashbook.in",
      role: "TECHNICIAN",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("technician_profiles").doc(TECH_UID).set({
      userId: TECH_UID,
      displayName: "Rajesh Tech",
      specializations: ["AC"],
      experienceYears: 5,
      verified: true,
      available: true,
      ratingAvg: 4.8,
      completedJobs: 10,
      commissionPercent: 15,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OTHER_TECH_UID).set({
      userId: OTHER_TECH_UID,
      displayName: "Sunil Unverified",
      email: "sunil@flashbook.in",
      role: "TECHNICIAN",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("technician_profiles").doc(OTHER_TECH_UID).set({
      userId: OTHER_TECH_UID,
      displayName: "Sunil Unverified",
      specializations: ["AC"],
      experienceYears: 2,
      verified: false,
      available: true,
      ratingAvg: 0,
      completedJobs: 0,
      commissionPercent: 15,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bookings").doc("bk_b4_req").set({
      bookingCode: "FB-2026-610001",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 10 AM",
      issueSummary: "Regular foam wash service",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bookings").doc("bk_b4_job").set({
      bookingCode: "FB-2026-610002",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      assignedTechnicianId: TECH_UID,
      status: "ASSIGNED",
      preferredSlot: "Tomorrow 12 PM",
      issueSummary: "Assigned job for Rajesh",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // 1. Admin CANNOT assign unverified technician; CAN assign verified technician
  await assertFails(
    admin.collection("bookings").doc("bk_b4_req").update({
      assignedTechnicianId: OTHER_TECH_UID,
      status: "ASSIGNED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    admin.collection("booking_assignments").doc("asgn_bad").set({
      bookingId: "bk_b4_req",
      technicianId: OTHER_TECH_UID,
      assignedByUid: ADMIN_UID,
      active: true,
      assignedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    admin.collection("bookings").doc("bk_b4_req").update({
      assignedTechnicianId: TECH_UID,
      status: "ASSIGNED",
      updatedAt: pastDate(1000),
    })
  );

  // 2. Verified technician CAN read & update assigned job
  await assertSucceeds(tech.collection("bookings").doc("bk_b4_job").get());
  await assertSucceeds(
    tech.collection("bookings").doc("bk_b4_job").update({
      status: "SCHEDULED",
      updatedAt: pastDate(900),
    })
  );

  // 3. Admin demoting technician WITHOUT unverifying tech profile MUST fail
  await assertFails(
    admin.collection("users").doc(TECH_UID).update({
      role: "CUSTOMER",
      updatedAt: pastDate(800),
    })
  );

  // 4. Admin demoting technician WITH atomic unverify succeeds
  const demoteBatch = admin.batch();
  demoteBatch.update(admin.collection("users").doc(TECH_UID), {
    role: "CUSTOMER",
    updatedAt: pastDate(800),
  });
  demoteBatch.update(admin.collection("technician_profiles").doc(TECH_UID), {
    verified: false,
    available: false,
    updatedAt: pastDate(800),
  });
  await assertSucceeds(demoteBatch.commit());

  // 5. Demoted technician can NO LONGER read the booking address, list jobs, or update the job
  await assertFails(tech.collection("bookings").doc("bk_b4_job").get());
  await assertFails(
    tech.collection("bookings").where("assignedTechnicianId", "==", TECH_UID).get()
  );
  await assertFails(
    tech.collection("bookings").doc("bk_b4_job").update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(700),
    })
  );
});

test("B5: audit logs scoped to participants, reviews list blocked for non-admins, complaint resolutionNotes denied on create", async () => {
  await seedCatalog();
  await seedVerifiedTech();
  const ts = pastDate(5000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bob = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("bookings").doc("bk_b5").set({
      bookingCode: "FB-2026-710001",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      assignedTechnicianId: TECH_UID,
      status: "COMPLETED",
      preferredSlot: "Tomorrow 10 AM",
      issueSummary: "Service completed for audit test",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("reviews").doc("bk_b5_" + CUSTOMER_UID).set({
      bookingId: "bk_b5",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      rating: 5,
      comment: "Great work on time",
      createdAt: ts,
    });
  });

  // 1. Non-admin audit log about unrelated booking is denied; participant audit log is allowed
  await assertFails(
    bob.collection("audit_logs").doc("log_b5_bob_bad").set({
      actorUid: OTHER_CUSTOMER_UID,
      actorRole: "CUSTOMER",
      action: "BOOKING_CREATED",
      entityType: "Booking",
      entityId: "bk_b5",
      summary: "Forged log about Alice's booking",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("audit_logs").doc("log_b5_alice_ok").set({
      actorUid: CUSTOMER_UID,
      actorRole: "CUSTOMER",
      action: "STATUS_CHANGED",
      entityType: "Booking",
      entityId: "bk_b5",
      previousState: "IN_PROGRESS",
      newState: "COMPLETED",
      summary: "Alice booking status updated",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    tech.collection("audit_logs").doc("log_b5_tech_ok").set({
      actorUid: TECH_UID,
      actorRole: "TECHNICIAN",
      action: "STATUS_CHANGED",
      entityType: "Booking",
      entityId: "bk_b5",
      previousState: "IN_PROGRESS",
      newState: "COMPLETED",
      summary: "Tech booking status updated",
      createdAt: ts,
    })
  );

  // 2. Listing all reviews is denied for non-admins; own filtered list allowed
  await assertFails(bob.collection("reviews").get());
  await assertFails(alice.collection("reviews").get());
  await assertSucceeds(
    alice.collection("reviews").where("customerId", "==", CUSTOMER_UID).get()
  );

  // 3. Customer pre-filling complaint resolutionNotes on create is denied; without it allowed
  await assertFails(
    alice.collection("complaints").doc("bk_b5_" + CUSTOMER_UID).set({
      bookingId: "bk_b5",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      category: "Delay",
      description: "Pre-filling fake admin resolution",
      status: "OPEN",
      resolutionNotes: "Refund approved by admin",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("complaints").doc("bk_b5_" + CUSTOMER_UID).set({
      bookingId: "bk_b5",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      category: "Delay",
      description: "Arrived 30 minutes late",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("C1: booking requires valid customerPhone matching user profile", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("society_memberships").doc(CUSTOMER_UID + "_soc_vazirabad").set({
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      wing: "A",
      flatNumber: "402",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Resident",
      email: "alice@example.com",
      phone: "+919876543210",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const base = {
    bookingCode: "FB-2026-810001",
    customerId: CUSTOMER_UID,
    societyId: "soc_vazirabad",
    flatNumber: "A-402",
    categoryId: "cat_ac",
    packageId: "pkg_ac_foam",
    status: "REQUESTED",
    preferredSlot: "Tomorrow 10 AM",
    issueSummary: "Routine AC foam wash check",
    discountPercent: 0,
    requiresQuoteApproval: false,
    paymentStatus: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  };

  // Missing customerPhone -> denied
  await assertFails(alice.collection("bookings").doc("bk_c1_missing").set(base));
  // Spoofed/different phone -> denied
  await assertFails(alice.collection("bookings").doc("bk_c1_wrong").set({ ...base, customerPhone: "+919999999999" }));
  // Invalid short phone -> denied
  await assertFails(alice.collection("bookings").doc("bk_c1_short").set({ ...base, customerPhone: "123" }));
  // Whitespace-only or dashes-only phone -> denied
  await assertFails(alice.collection("bookings").doc("bk_c1_spaces").set({ ...base, customerPhone: "          " }));
  await assertFails(alice.collection("bookings").doc("bk_c1_dashes").set({ ...base, customerPhone: "----------" }));
  // Matching valid phone -> allowed
  await assertSucceeds(alice.collection("bookings").doc("bk_c1_ok").set({ ...base, customerPhone: "+919876543210" }));
});

test("C2: admin assignment copies verified technician name and phone matching tech profile", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(TECH_UID).set({
      userId: TECH_UID,
      displayName: "Rajesh Tech",
      email: "rajesh@flashbook.in",
      phone: "+919811122233",
      role: "TECHNICIAN",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("technician_profiles").doc(TECH_UID).set({
      userId: TECH_UID,
      displayName: "Rajesh Tech",
      phone: "+919811122233",
      specializations: ["AC"],
      experienceYears: 5,
      verified: true,
      available: true,
      ratingAvg: 4.8,
      completedJobs: 12,
      commissionPercent: 15,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bookings").doc("bk_c2").set({
      bookingCode: "FB-2026-910001",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      customerPhone: "+919876543210",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 10 AM",
      issueSummary: "Routine AC foam wash service",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Customer cannot read tech profile directly (privacy kept)
  await assertFails(alice.collection("technician_profiles").doc(TECH_UID).get());

  // Admin cannot save invalid phone on tech profile
  await assertFails(
    admin.collection("technician_profiles").doc(TECH_UID).update({
      phone: "123",
      updatedAt: pastDate(1000),
    })
  );

  // Admin can save valid phone on tech profile
  await assertSucceeds(
    admin.collection("technician_profiles").doc(TECH_UID).update({
      phone: "+919811122244",
      updatedAt: pastDate(1000),
    })
  );

  // Admin cannot spoof mismatched technicianName or technicianPhone on booking update
  await assertFails(
    admin.collection("bookings").doc("bk_c2").update({
      assignedTechnicianId: TECH_UID,
      technicianName: "Fake Name",
      technicianPhone: "+919811122244",
      status: "ASSIGNED",
      updatedAt: pastDate(900),
    })
  );
  await assertFails(
    admin.collection("bookings").doc("bk_c2").update({
      assignedTechnicianId: TECH_UID,
      technicianName: "Rajesh Tech",
      technicianPhone: "+919999999999",
      status: "ASSIGNED",
      updatedAt: pastDate(900),
    })
  );

  // Matching copy from technician_profiles succeeds
  await assertSucceeds(
    admin.collection("bookings").doc("bk_c2").update({
      assignedTechnicianId: TECH_UID,
      technicianName: "Rajesh Tech",
      technicianPhone: "+919811122244",
      status: "ASSIGNED",
      updatedAt: pastDate(900),
    })
  );
});

test("C3: customer can cancel SCHEDULED booking (D3), notify tech, and tech can mark REASSIGNMENT_REQUIRED", async () => {
  await seedCatalog();
  await seedVerifiedTech();
  const ts = pastDate(5000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();

  const makeBk = (status) => ({
    bookingCode: "FB-2026-920001",
    customerId: CUSTOMER_UID,
    societyId: "soc_vazirabad",
    flatNumber: "A-402",
    customerPhone: "+919876543210",
    categoryId: "cat_ac",
    packageId: "pkg_ac_foam",
    assignedTechnicianId: TECH_UID,
    status,
    preferredSlot: "Tomorrow 10 AM",
    issueSummary: "Routine AC foam wash service",
    discountPercent: 0,
    requiresQuoteApproval: false,
    paymentStatus: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("bookings").doc("bk_c3_sched").set(makeBk("SCHEDULED"));
    await db.collection("bookings").doc("bk_c3_tech").set({
      ...makeBk("ASSIGNED"),
      bookingCode: "FB-2026-920002",
    });
    await db.collection("bookings").doc("bk_c3_inprog").set({
      ...makeBk("IN_PROGRESS"),
      bookingCode: "FB-2026-920003",
    });
  });

  // Customer cannot cancel IN_PROGRESS (only DISPUTED allowed)
  await assertFails(
    alice.collection("bookings").doc("bk_c3_inprog").update({
      status: "CANCELLED",
      updatedAt: pastDate(1000),
    })
  );

  // Customer CAN cancel SCHEDULED (D3)
  await assertSucceeds(
    alice.collection("bookings").doc("bk_c3_sched").update({
      status: "CANCELLED",
      updatedAt: pastDate(1000),
    })
  );

  // Customer can notify assigned tech with fixed CANCELLED template (free text denied)
  await assertFails(
    alice.collection("notifications").doc("notif_c3_bad").set({
      recipientId: TECH_UID,
      title: "FB-2026-920001: Cancelled",
      message: "Free text scam link here",
      type: "STATUS",
      bookingId: "bk_c3_sched",
      read: false,
      createdAt: pastDate(900),
    })
  );
  await assertSucceeds(
    alice.collection("notifications").doc("notif_c3_ok").set({
      recipientId: TECH_UID,
      title: "FB-2026-920001: Cancelled",
      message: "Customer cancelled booking FB-2026-920001.",
      type: "STATUS",
      bookingId: "bk_c3_sched",
      read: false,
      createdAt: pastDate(900),
    })
  );

  // Assigned verified tech CAN mark ASSIGNED job as REASSIGNMENT_REQUIRED ("Can't Attend")
  await assertSucceeds(
    tech.collection("bookings").doc("bk_c3_tech").update({
      status: "REASSIGNMENT_REQUIRED",
      updatedAt: pastDate(900),
    })
  );

  // Tech still cannot cancel directly
  await assertFails(
    tech.collection("bookings").doc("bk_c3_tech").update({
      status: "CANCELLED",
      updatedAt: pastDate(800),
    })
  );
});

test("C6: assigned verified tech confirms cash (stays PENDING) and UPI references are single-use", async () => {
  await seedCatalog();
  await seedVerifiedTech();
  const ts = pastDate(5000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bob = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();
  const otherTech = testEnv.authenticatedContext(OTHER_TECH_UID).firestore();

  const makeBk = (uid, flat) => ({
    bookingCode: "FB-2026-930001",
    customerId: uid,
    societyId: "soc_vazirabad",
    flatNumber: flat,
    customerPhone: "+919876543210",
    categoryId: "cat_ac",
    packageId: "pkg_ac_foam",
    assignedTechnicianId: TECH_UID,
    status: "COMPLETED",
    preferredSlot: "Tomorrow 10 AM",
    issueSummary: "Routine AC foam wash service",
    discountPercent: 0,
    requiresQuoteApproval: false,
    paymentStatus: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("bookings").doc("bk_c6_cash").set(makeBk(CUSTOMER_UID, "A-402"));
    await db.collection("bookings").doc("bk_c6_upi1").set({ ...makeBk(CUSTOMER_UID, "A-402"), bookingCode: "FB-2026-930002" });
    await db.collection("bookings").doc("bk_c6_upi2").set({ ...makeBk(OTHER_CUSTOMER_UID, "B-202"), bookingCode: "FB-2026-930003" });
    await db.collection("payments").doc("bk_c6_cash").set({
      bookingId: "bk_c6_cash",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 599,
      commissionAmount: 0,
      mode: "CASH",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Unassigned tech cannot confirm cash
  await assertFails(
    otherTech.collection("payments").doc("bk_c6_cash").update({
      techCashConfirmed: true,
      updatedAt: pastDate(1000),
    })
  );

  // Assigned tech cannot mark VERIFIED or alter commission
  await assertFails(
    tech.collection("payments").doc("bk_c6_cash").update({
      techCashConfirmed: true,
      status: "VERIFIED",
      updatedAt: pastDate(1000),
    })
  );

  // Assigned verified tech CAN confirm cash received while keeping status PENDING
  await assertSucceeds(
    tech.collection("payments").doc("bk_c6_cash").update({
      techCashConfirmed: true,
      updatedAt: pastDate(1000),
    })
  );

  // Customer cannot mutate mode/ref after tech confirmed cash (even with atomic upi_references claim)
  const lockedCashBatch = alice.batch();
  lockedCashBatch.update(alice.collection("payments").doc("bk_c6_cash"), {
    mode: "UPI_REF",
    referenceCode: "UTR777777",
    updatedAt: pastDate(900),
  });
  lockedCashBatch.set(alice.collection("upi_references").doc("UTR777777"), {
    bookingId: "bk_c6_cash",
    claimedBy: CUSTOMER_UID,
    createdAt: pastDate(900),
  });
  await assertFails(lockedCashBatch.commit());

  // Allowed twin: when tech has NOT confirmed cash, customer can switch CASH -> UPI_REF with claim batch
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("bookings").doc("bk_c6_switch").set({
      ...makeBk(CUSTOMER_UID, "A-402"),
      bookingCode: "FB-2026-930004",
    });
    await ctx.firestore().collection("payments").doc("bk_c6_switch").set({
      bookingId: "bk_c6_switch",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 599,
      commissionAmount: 0,
      mode: "CASH",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  const switchCashBatch = alice.batch();
  switchCashBatch.update(alice.collection("payments").doc("bk_c6_switch"), {
    mode: "UPI_REF",
    referenceCode: "UTR777777",
    updatedAt: pastDate(900),
  });
  switchCashBatch.set(alice.collection("upi_references").doc("UTR777777"), {
    bookingId: "bk_c6_switch",
    claimedBy: CUSTOMER_UID,
    createdAt: pastDate(900),
  });
  await assertSucceeds(switchCashBatch.commit());

  // UPI_REF without claiming upi_references doc fails
  await assertFails(
    alice.collection("payments").doc("bk_c6_upi1").set({
      bookingId: "bk_c6_upi1",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 599,
      commissionAmount: 0,
      mode: "UPI_REF",
      referenceCode: "UTR555666",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Atomic UPI_REF + upi_references claim succeeds
  const claimBatch = alice.batch();
  claimBatch.set(alice.collection("payments").doc("bk_c6_upi1"), {
    bookingId: "bk_c6_upi1",
    customerId: CUSTOMER_UID,
    technicianId: TECH_UID,
    amount: 599,
    commissionAmount: 0,
    mode: "UPI_REF",
    referenceCode: "UTR555666",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });
  claimBatch.set(alice.collection("upi_references").doc("UTR555666"), {
    bookingId: "bk_c6_upi1",
    claimedBy: CUSTOMER_UID,
    createdAt: ts,
  });
  await assertSucceeds(claimBatch.commit());

  // Reusing same UTR on another booking fails (single-use)
  const reuseBatch = bob.batch();
  reuseBatch.set(bob.collection("payments").doc("bk_c6_upi2"), {
    bookingId: "bk_c6_upi2",
    customerId: OTHER_CUSTOMER_UID,
    technicianId: TECH_UID,
    amount: 599,
    commissionAmount: 0,
    mode: "UPI_REF",
    referenceCode: "UTR555666",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });
  reuseBatch.set(bob.collection("upi_references").doc("UTR555666"), {
    bookingId: "bk_c6_upi2",
    claimedBy: OTHER_CUSTOMER_UID,
    createdAt: ts,
  });
  await assertFails(reuseBatch.commit());

  // Stranger cannot probe claimed UTR doc
  await assertFails(bob.collection("upi_references").doc("UTR555666").get());
  // Deleting or overwriting claimed UTR doc is denied
  await assertFails(alice.collection("upi_references").doc("UTR555666").delete());
});

test("C6b: changing payment to used UPI ref, lowercase/spaced reuse, and orphan ref claim are denied", async () => {
  await seedCatalog();
  await seedVerifiedTech();
  const ts = pastDate(5000);
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bob = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();

  const makeBk = (uid, flat, code) => ({
    bookingCode: code,
    customerId: uid,
    societyId: "soc_vazirabad",
    flatNumber: flat,
    customerPhone: "+919876543210",
    categoryId: "cat_ac",
    packageId: "pkg_ac_foam",
    assignedTechnicianId: TECH_UID,
    status: "COMPLETED",
    preferredSlot: "Tomorrow 10 AM",
    issueSummary: "Routine AC foam wash service",
    discountPercent: 0,
    requiresQuoteApproval: false,
    paymentStatus: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  });

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("bookings").doc("bk_c6b_used").set(makeBk(CUSTOMER_UID, "A-402", "FB-2026-940001"));
    await db.collection("bookings").doc("bk_c6b_alice2").set(makeBk(CUSTOMER_UID, "A-402", "FB-2026-940002"));
    await db.collection("bookings").doc("bk_c6b_bob").set(makeBk(OTHER_CUSTOMER_UID, "B-202", "FB-2026-940003"));
    await db.collection("bookings").doc("bk_c6b_orphan").set(makeBk(CUSTOMER_UID, "A-402", "FB-2026-940004"));

    await db.collection("payments").doc("bk_c6b_used").set({
      bookingId: "bk_c6b_used",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 599,
      commissionAmount: 0,
      mode: "UPI_REF",
      referenceCode: "UTR555666",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("upi_references").doc("UTR555666").set({
      bookingId: "bk_c6b_used",
      claimedBy: CUSTOMER_UID,
      createdAt: ts,
    });
    await db.collection("payments").doc("bk_c6b_alice2").set({
      bookingId: "bk_c6b_alice2",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 599,
      commissionAmount: 0,
      mode: "CASH",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("payments").doc("bk_c6b_bob").set({
      bookingId: "bk_c6b_bob",
      customerId: OTHER_CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 599,
      commissionAmount: 0,
      mode: "CASH",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // 1a. Changing payment to an already-used UPI ref WITHOUT claim batch (same owner) -> denied
  await assertFails(
    alice.collection("payments").doc("bk_c6b_alice2").update({
      mode: "UPI_REF",
      referenceCode: "UTR555666",
      updatedAt: pastDate(1000),
    })
  );

  // 1b. Changing payment to an already-used UPI ref WITH claim batch (same owner) -> denied
  const usedUpdateSame = alice.batch();
  usedUpdateSame.update(alice.collection("payments").doc("bk_c6b_alice2"), {
    mode: "UPI_REF",
    referenceCode: "UTR555666",
    updatedAt: pastDate(1000),
  });
  usedUpdateSame.set(alice.collection("upi_references").doc("UTR555666"), {
    bookingId: "bk_c6b_alice2",
    claimedBy: CUSTOMER_UID,
    createdAt: pastDate(1000),
  });
  await assertFails(usedUpdateSame.commit());

  // 1c. Changing payment to an already-used UPI ref WITH claim batch (other user Bob) -> denied
  const usedUpdateBob = bob.batch();
  usedUpdateBob.update(bob.collection("payments").doc("bk_c6b_bob"), {
    mode: "UPI_REF",
    referenceCode: "UTR555666",
    updatedAt: pastDate(1000),
  });
  usedUpdateBob.set(bob.collection("upi_references").doc("UTR555666"), {
    bookingId: "bk_c6b_bob",
    claimedBy: OTHER_CUSTOMER_UID,
    createdAt: pastDate(1000),
  });
  await assertFails(usedUpdateBob.commit());

  // 2. Reusing UPI ref in lowercase ("utr555666") -> denied
  const lowerUpdate = bob.batch();
  lowerUpdate.update(bob.collection("payments").doc("bk_c6b_bob"), {
    mode: "UPI_REF",
    referenceCode: "utr555666",
    updatedAt: pastDate(1000),
  });
  lowerUpdate.set(bob.collection("upi_references").doc("utr555666"), {
    bookingId: "bk_c6b_bob",
    claimedBy: OTHER_CUSTOMER_UID,
    createdAt: pastDate(1000),
  });
  await assertFails(lowerUpdate.commit());

  // 3. Reusing UPI ref with spaces ("UTR 555666" and " UTR555666 ") -> denied
  for (const badRef of ["UTR 555666", " UTR555666 "]) {
    const spaceBatch = bob.batch();
    spaceBatch.update(bob.collection("payments").doc("bk_c6b_bob"), {
      mode: "UPI_REF",
      referenceCode: badRef,
      updatedAt: pastDate(1000),
    });
    spaceBatch.set(bob.collection("upi_references").doc(badRef), {
      bookingId: "bk_c6b_bob",
      claimedBy: OTHER_CUSTOMER_UID,
      createdAt: pastDate(1000),
    });
    await assertFails(spaceBatch.commit());
  }

  // Allowed twin: changing payment to a fresh uppercase ref with atomic claim batch succeeds
  const freshUpdate = alice.batch();
  freshUpdate.update(alice.collection("payments").doc("bk_c6b_alice2"), {
    mode: "UPI_REF",
    referenceCode: "UTR_FRESH2",
    updatedAt: pastDate(900),
  });
  freshUpdate.set(alice.collection("upi_references").doc("UTR_FRESH2"), {
    bookingId: "bk_c6b_alice2",
    claimedBy: CUSTOMER_UID,
    createdAt: pastDate(900),
  });
  await assertSucceeds(freshUpdate.commit());

  // 4. Claiming a upi_references doc WITHOUT a payment write -> denied
  await assertFails(
    alice.collection("upi_references").doc("UTR_ORPHAN").set({
      bookingId: "bk_c6b_orphan",
      claimedBy: CUSTOMER_UID,
      createdAt: pastDate(900),
    })
  );

  // Allowed twin: claiming upi_references WITH matching payment write succeeds
  const validPairBatch = alice.batch();
  validPairBatch.set(alice.collection("payments").doc("bk_c6b_orphan"), {
    bookingId: "bk_c6b_orphan",
    customerId: CUSTOMER_UID,
    technicianId: TECH_UID,
    amount: 599,
    commissionAmount: 0,
    mode: "UPI_REF",
    referenceCode: "UTR_ORPHAN",
    status: "PENDING",
    createdAt: pastDate(800),
    updatedAt: pastDate(800),
  });
  validPairBatch.set(alice.collection("upi_references").doc("UTR_ORPHAN"), {
    bookingId: "bk_c6b_orphan",
    claimedBy: CUSTOMER_UID,
    createdAt: pastDate(800),
  });
  await assertSucceeds(validPairBatch.commit());
});

test("Legacy bookings and technicians without phone still work", async () => {
  await seedCatalog();
  const ts = pastDate(5000);
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const tech = testEnv.authenticatedContext(TECH_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    // Pre-change customer & tech with NO phone field
    await db.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Legacy Customer",
      email: "legacy.alice@example.com",
      role: "CUSTOMER",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(TECH_UID).set({
      userId: TECH_UID,
      displayName: "Legacy Tech",
      email: "legacy.tech@flashbook.in",
      role: "TECHNICIAN",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("technician_profiles").doc(TECH_UID).set({
      userId: TECH_UID,
      displayName: "Legacy Tech",
      specializations: ["AC"],
      experienceYears: 4,
      verified: true,
      available: true,
      ratingAvg: 4.7,
      completedJobs: 9,
      commissionPercent: 15,
      createdAt: ts,
      updatedAt: ts,
    });
    // Pre-change bookings with NO customerPhone, technicianName, or technicianPhone
    await db.collection("bookings").doc("bk_legacy").set({
      bookingCode: "FB-2026-950001",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      status: "REQUESTED",
      preferredSlot: "Tomorrow 10 AM",
      issueSummary: "Legacy booking without phone",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bookings").doc("bk_legacy_cancel").set({
      bookingCode: "FB-2026-950002",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-402",
      categoryId: "cat_ac",
      packageId: "pkg_ac_foam",
      assignedTechnicianId: TECH_UID,
      status: "SCHEDULED",
      preferredSlot: "Tomorrow 2 PM",
      issueSummary: "Legacy scheduled booking without phone",
      discountPercent: 0,
      requiresQuoteApproval: false,
      paymentStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // 1. Legacy tech (no phone) and admin can update tech profile while keeping phone omitted
  await assertSucceeds(
    tech.collection("technician_profiles").doc(TECH_UID).update({
      available: false,
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    admin.collection("technician_profiles").doc(TECH_UID).update({
      experienceYears: 5,
      available: true,
      updatedAt: pastDate(1400),
    })
  );

  // 2. Admin assigns legacy tech without setting technicianName/technicianPhone
  await assertSucceeds(
    admin.collection("bookings").doc("bk_legacy").update({
      assignedTechnicianId: TECH_UID,
      status: "ASSIGNED",
      updatedAt: pastDate(1300),
    })
  );
  // Admin can copy technicianName with empty technicianPhone when tech has no phone
  await assertSucceeds(
    admin.collection("bookings").doc("bk_legacy").update({
      technicianName: "Legacy Tech",
      technicianPhone: "",
      updatedAt: pastDate(1250),
    })
  );
  // Admin still cannot spoof a non-empty phone for a tech with no phone
  await assertFails(
    admin.collection("bookings").doc("bk_legacy").update({
      technicianPhone: "+919999999999",
      updatedAt: pastDate(1240),
    })
  );

  // 3. Legacy tech reads and completes legacy booking (no customerPhone)
  await assertSucceeds(tech.collection("bookings").doc("bk_legacy").get());
  await assertSucceeds(
    tech.collection("bookings").doc("bk_legacy").update({
      status: "SCHEDULED",
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    tech.collection("bookings").doc("bk_legacy").update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(1100),
    })
  );
  await assertSucceeds(
    tech.collection("bookings").doc("bk_legacy").update({
      status: "COMPLETED",
      completionNotes: "Completed legacy booking cleanly.",
      updatedAt: pastDate(1000),
    })
  );

  // 4. Customer creates CASH payment and legacy tech confirms cash received
  await assertSucceeds(
    alice.collection("payments").doc("bk_legacy").set({
      bookingId: "bk_legacy",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 599,
      commissionAmount: 0,
      mode: "CASH",
      status: "PENDING",
      createdAt: pastDate(900),
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    tech.collection("payments").doc("bk_legacy").update({
      techCashConfirmed: true,
      updatedAt: pastDate(800),
    })
  );

  // 5. Customer cancels legacy SCHEDULED booking and notifies legacy tech
  await assertSucceeds(alice.collection("bookings").doc("bk_legacy_cancel").get());
  await assertSucceeds(
    alice.collection("bookings").doc("bk_legacy_cancel").update({
      status: "CANCELLED",
      updatedAt: pastDate(700),
    })
  );
  await assertSucceeds(
    alice.collection("notifications").doc("notif_legacy_cancel").set({
      recipientId: TECH_UID,
      title: "FB-2026-950002: Cancelled",
      message: "Customer cancelled booking FB-2026-950002.",
      type: "STATUS",
      bookingId: "bk_legacy_cancel",
      read: false,
      createdAt: pastDate(600),
    })
  );
});





