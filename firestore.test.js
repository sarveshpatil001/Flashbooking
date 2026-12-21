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
  const ts = pastDate(8000);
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
  const ts = pastDate(8000);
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

  // Campaign has participantCount=4 < minParticipants=5, so discountPercent=20 is denied while discountPercent=0 succeeds
  await assertFails(
    alice.collection("bookings").doc("bk_early_disc").set({
      bookingCode: "FB-2026-0098",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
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

  // Unlock campaign in seed — booking with discount STILL fails without joining campaign
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("group_booking_campaigns").doc("camp_ac_summer").update({
      participantCount: 5,
    });
  });

  await assertFails(
    alice.collection("bookings").doc("bk_no_part").set({
      bookingCode: "FB-2026-0097",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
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

  // Seed participant doc, and verify matching discount booking succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("group_booking_participants").doc("camp_ac_summer_" + CUSTOMER_UID).set({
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
    alice.collection("bookings").doc("bk_fixed").set({
      bookingCode: "FB-2026-0002",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "B-104",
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
    admin.collection("bookings").doc("bk_fixed").update({
      assignedTechnicianId: TECH_UID,
      status: "ASSIGNED",
      updatedAt: pastDate(5000),
    })
  );

  await assertSucceeds(
    tech.collection("bookings").doc("bk_fixed").update({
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

  // Customer cannot create VERIFIED payment directly
  await assertFails(
    alice.collection("payments").doc("bk_pay").set({
      bookingId: "bk_pay",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 599,
      commissionAmount: 90,
      mode: "UPI_REF",
      referenceCode: "UTR12345",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Customer cannot underpay (e.g. Rs 1 on a Rs 599 fixed-price package)
  await assertFails(
    alice.collection("payments").doc("bk_pay").set({
      bookingId: "bk_pay",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 1,
      commissionAmount: 0.15,
      mode: "UPI_REF",
      referenceCode: "UTR12345",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Customer cannot misattribute payment to a different technician
  await assertFails(
    alice.collection("payments").doc("bk_pay").set({
      bookingId: "bk_pay",
      customerId: CUSTOMER_UID,
      technicianId: OTHER_TECH_UID,
      amount: 599,
      commissionAmount: 90,
      mode: "UPI_REF",
      referenceCode: "UTR12345",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid PENDING payment record with commissionAmount=0 (computed by Admin on verification)
  await assertSucceeds(
    alice.collection("payments").doc("bk_pay").set({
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
    })
  );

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
      status: "PENDING",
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

  // Notification to the booking's assigned technician is allowed
  await assertSucceeds(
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

  // Complaint misattribution to wrong technician is denied
  await assertFails(
    alice.collection("complaints").doc("comp_bad_tech").set({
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

  // Technician cannot rewrite inspection report after booking left INSPECTION
  await assertFails(
    tech.collection("inspection_reports").doc("insp_sec").update({
      diagnosis: "Rewritten after job completed",
      updatedAt: pastDate(500),
    })
  );

  // Payment with non-zero customer-supplied commission is denied
  await assertFails(
    alice.collection("payments").doc("bk_sec").set({
      bookingId: "bk_sec",
      customerId: CUSTOMER_UID,
      technicianId: TECH_UID,
      amount: 1800,
      commissionAmount: 270,
      mode: "UPI_REF",
      referenceCode: "UTR998877",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Payment matching quotedAmount (1800) with commissionAmount=0 succeeds
  await assertSucceeds(
    alice.collection("payments").doc("bk_sec").set({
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
    })
  );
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
    await db.collection("group_booking_participants").doc("camp_ac_summer_" + CUSTOMER_UID).set({
      campaignId: "camp_ac_summer",
      userId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-101",
      createdAt: ts,
    });
  });
  await assertFails(
    alice.collection("bookings").doc("bk_closed_camp").set({
      bookingCode: "FB-2026-9991",
      customerId: CUSTOMER_UID,
      societyId: "soc_vazirabad",
      flatNumber: "A-101",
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
    })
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



