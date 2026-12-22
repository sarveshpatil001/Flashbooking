⚡ Flashbook

<p align="center">
  <strong>Book • Fix • Relax</strong>
</p><p align="center">
  <b>Society-First Home Services Booking Platform</b>
</p><p align="center">
  <i>Your Home. Our Service.</i>
</p><p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white" />
  <img src="https://img.shields.io/badge/Design-Material%203-6750A4" />
  <img src="https://img.shields.io/badge/Backend-Firebase-FFCA28?logo=firebase&logoColor=black" />
  <img src="https://img.shields.io/badge/Firestore%20Rules-24%2F24%20Passing-success" />
  <img src="https://img.shields.io/badge/Mutation%20Tests-9%2F9%20Killed-success" />
</p>---

🚀 Overview

Flashbook is a society-first home services booking platform designed to connect residents of gated housing societies with verified local technicians and trusted service professionals through a structured, role-based digital experience.

Starting in Nanded, Maharashtra, India, Flashbook aims to make home maintenance simpler, more reliable, transparent, and accessible.

The platform replaces fragmented service discovery and informal booking arrangements with a centralized system for service selection, technician assignment, inspections, quotations, booking management, payment tracking, and service accountability.

Flashbook begins with a focused housing society model, creating a controlled environment to build trust, validate demand, and establish operational reliability before expanding into a broader local services marketplace.

«Your Home. Our Service.»

🌍 Vision

To organize India's fragmented local service economy into a reliable, transparent, and accessible service network.

Flashbook starts with housing societies and evolves toward a broader platform where individuals and businesses can book trusted professionals for everyday work, repairs, maintenance, and essential services.

Mission

- Make reliable local services easier to discover and book.
- Build trust between customers and service professionals.
- Introduce transparent pricing and structured quotations.
- Improve service accountability through organized workflows.
- Enable society-level group bookings and shared discounts.
- Build a scalable local service network without relying on a large full-time technician workforce.

The strategy: Start local. Establish trust. Build repeatable operations. Expand intelligently.

---

📱 Core Features

👤 Residents / Customers

- Google Sign-In authentication.
- Society registration and membership verification.
- Verified society and flat-based booking eligibility.
- Browse service categories, packages, and pricing.
- Book fixed-price and inspection-based services.
- Track booking status and assigned technician.
- Receive and review inspection reports.
- Approve or reject itemized repair quotations.
- Join society group-booking discount campaigns.
- Access eligible society-level discounts.
- Record cash and UPI reference-based payments.
- Cancel bookings where permitted by the booking lifecycle.
- Submit reviews and complaints.
- Contact assigned technicians through the Android dialer.
- Access booking information through a structured workflow.

🔧 Technicians

- Verified technician profiles.
- Role-gated technician access.
- View assigned bookings only.
- Access authorized customer and job information.
- Submit inspection reports.
- Prepare itemized repair quotations.
- Request reassignment when unavailable.
- Update booking progress.
- Confirm reported cash receipt.
- Complete jobs with service notes.
- Operate within controlled booking-state transitions.

🛡️ Society Administrators

- Verify and manage society memberships.
- Manage service categories, packages, and catalog entries.
- Create and manage group-booking campaigns.
- Verify and assign technicians.
- Manage technician verification and role transitions.
- Resolve disputes and reassignment requests.
- Review refund-pending workflows.
- Reconcile payment records.
- Calculate platform commission.
- Access scoped administrative audit records.
- Maintain operational oversight of society bookings.

---

🎨 Design Philosophy

Flashbook follows an energetic, cool, classic, and professional visual identity.

Brand Identity

Color| Purpose
Midnight Navy| Trust, professionalism, stability
Electric Blue| Technology, speed, action
Champagne Gold| Premium identity and highlights
Platinum White| Clean layouts and readability

UI Principles

- Modern native Android experience.
- Clean Jetpack Compose interface.
- Material 3 design system.
- Intuitive navigation and interaction.
- Role-based dashboards.
- Clear booking status indicators.
- Transparent service pricing.
- Mobile-first layouts.
- Consistent visual hierarchy.
- Accessible and readable UI components.

---

🏗️ Technology Stack

Component| Technology
Platform| Android
Language| Kotlin "2.4.21"
UI Framework| Jetpack Compose
Design System| Material 3
Compose BOM| "2026.06.01"
Build System| Gradle Kotlin DSL
Android Gradle Plugin| "9.1.1"
Code Generation| KSP "2.3.14"
Authentication| Firebase Authentication
Google Sign-In| Jetpack Credential Manager "1.5.0"
Google Identity| "googleid 1.1.1"
Database| Cloud Firestore
Firebase BOM| "35.1.0"
State Management| ViewModel + StateFlow
Async Operations| Kotlin Coroutines "1.10.2"
Lifecycle Integration| "collectAsStateWithLifecycle"
Unit Testing| JUnit "4.13.2"
Android Testing| Robolectric "4.16.1"
UI Testing| Compose UI Testing
Backend Testing| Firebase Rules Unit Testing
Rules Test SDK| "@firebase/rules-unit-testing 5.0.2"
Firebase Test SDK| "firebase 12.19.0"
Firebase CLI| "firebase-tools 15.38.1"
CI/CD| GitHub Actions
CI Runtime| Node.js 22 + Java 21

---

🔐 Security Architecture

Flashbook follows a default-deny, least-privilege security model with explicit role-based access control and Firestore validation.

Security is designed to protect user data, restrict unauthorized access, prevent privilege escalation, and enforce controlled booking operations.

Security Mechanisms

Security Control| Implementation
Authentication| Firebase Auth with Google Sign-In
Role Isolation| Self-assigned "ADMIN" and "TECHNICIAN" roles blocked
Admin Authorization| Dynamic admin delegation through "/admins/{uid}"
Society Verification| Verified membership required for eligible bookings
Flat Validation| Booking eligibility tied to verified society and flat records
Technician Verification| Verified technician profiles required for assignment
Booking Isolation| Technician access restricted to assigned jobs
Customer Privacy| Booking and contact details restricted to authorized participants
Deterministic IDs| Unique membership, participation, booking, and review records
Atomic Operations| Cross-document validation using "getAfter()" and "existsAfter()"
Quote Integrity| Controlled quotation submission and approval
Payment Integrity| Booking-linked payment validation and restricted field updates
UPI Reference Integrity| Strictly validated single-use reference claims
Commission Integrity| Customer-created payment records cannot directly claim platform commission
Notification Validation| Fixed templates and booking-state validation
Audit Records| Scoped, append-only client-written audit records
Android Permissions| Least-privilege permissions using "ACTION_DIAL"

Firestore Enforcement

The Firestore rules validate:

- Authentication and document ownership.
- Role-based access restrictions.
- Verified membership and technician status.
- Booking assignment and permitted state transitions.
- Required fields and immutable values.
- Cross-document preconditions.
- Sensitive payment and quotation updates.
- Duplicate and unauthorized record creation.
- Customer, technician, and administrator data boundaries.

The booking state machine is enforced through both application logic and Firestore security rules.

Security note: Firestore rules enforce access control and data integrity. They cannot independently prove real-world identity, payment settlement, or the integrity of events reported by a client.

---

🔄 Booking Lifecycle

Flashbook uses an explicit booking state machine to control booking progression, quotation approval, reassignment, disputes, and completion.

stateDiagram-v2
    [*] --> REQUESTED

    REQUESTED --> ASSIGNED
    REQUESTED --> CANCELLED

    ASSIGNED --> INSPECTION
    ASSIGNED --> SCHEDULED
    ASSIGNED --> REASSIGNMENT_REQUIRED
    ASSIGNED --> CANCELLED

    REASSIGNMENT_REQUIRED --> ASSIGNED
    REASSIGNMENT_REQUIRED --> CANCELLED

    INSPECTION --> QUOTE_SUBMITTED
    INSPECTION --> SCHEDULED
    INSPECTION --> CANCELLED

    QUOTE_SUBMITTED --> CUSTOMER_APPROVED
    QUOTE_SUBMITTED --> REJECTED
    QUOTE_SUBMITTED --> CANCELLED

    REJECTED --> REASSIGNMENT_REQUIRED
    REJECTED --> CANCELLED

    CUSTOMER_APPROVED --> SCHEDULED
    CUSTOMER_APPROVED --> CANCELLED

    SCHEDULED --> IN_PROGRESS
    SCHEDULED --> REASSIGNMENT_REQUIRED
    SCHEDULED --> CANCELLED

    IN_PROGRESS --> COMPLETED
    IN_PROGRESS --> DISPUTED

    COMPLETED --> REVIEWED
    COMPLETED --> DISPUTED

    DISPUTED --> REFUND_PENDING
    DISPUTED --> COMPLETED
    DISPUTED --> REASSIGNMENT_REQUIRED

    REFUND_PENDING --> REFUNDED

Workflow Guarantees

- Invalid state transitions are rejected.
- Booking ownership is validated.
- Technician permissions are assignment-dependent.
- Quote approval follows a controlled workflow.
- Payment preconditions are validated.
- Reassignment and dispute states are explicitly modeled.

Implementation: "BookingStateMachine.kt" and "firestore.rules"

---

💳 Payment & Reconciliation

Flashbook currently supports structured payment records and administrative reconciliation.

Supported Workflows

- Customer creates a payment record against an eligible booking.
- Payment amount is validated against applicable package or quotation pricing.
- Payment is linked to the booking and assigned technician.
- Customer-created payments begin in "PENDING".
- Customer-submitted commission is restricted to zero.
- Technician can confirm reported cash receipt.
- Cash confirmation does not independently settle the payment.
- Administrator verifies payment and calculates commission.
- UPI reference claims are validated for format and uniqueness.

Current Payment Boundaries

- No integrated payment gateway is claimed.
- UPI reference validation does not prove money was transferred.
- Cash receipt confirmation is a reported event.
- Payment verification remains an administrative responsibility.
- Refund states do not imply automated refund settlement.

---

📂 Project Structure

Flashbook/
│
├── app/
│   └── src/
│       ├── main/
│       │   └── java/com/example/
│       │       ├── MainActivity.kt
│       │       │
│       │       ├── data/
│       │       │   ├── AuthHelper
│       │       │   ├── Firestore Repositories
│       │       │   └── Error Handling
│       │       │
│       │       ├── domain/
│       │       │   ├── logic/
│       │       │   │   ├── BookingStateMachine
│       │       │   │   ├── QuoteDraftHelper
│       │       │   │   └── Validators
│       │       │   │
│       │       │   └── model/
│       │       │       ├── Enums
│       │       │       └── Data Models
│       │       │
│       │       └── ui/
│       │           ├── components/
│       │           ├── screens/
│       │           │   ├── Auth
│       │           │   ├── Customer
│       │           │   ├── Technician
│       │           │   ├── Admin
│       │           │   └── BookingDetailSheet
│       │           │
│       │           ├── theme/
│       │           │   ├── Color
│       │           │   ├── Theme
│       │           │   └── Typography
│       │           │
│       │           └── viewmodel/
│       │               └── FlashbookViewModel
│       │
│       ├── debug/
│       │   └── java/com/example/
│       │       └── AppCheckHelper.kt
│       │
│       ├── release/
│       │   └── java/com/example/
│       │       └── AppCheckHelper.kt
│       │
│       └── test/
│           └── java/com/example/
│               └── Domain & Robolectric Tests
│
├── .github/
│   └── workflows/
│       └── verify.yml
│
├── firestore.rules
├── firestore.test.js
├── firebase.json
├── package.json
├── package-lock.json
├── gradle/
└── README.md

---

📍 Initial Launch Strategy

Launch Market: Nanded, Maharashtra, India

Initial Target: Residents of gated housing societies.

Initial Service Categories

- AC Repair & Service
- Plumbing
- Electrical Work
- Home Cleaning
- General Home Maintenance

Society-First Approach

Flashbook's initial strategy is to build a controlled local service network.

1. Identify participating housing societies.
2. Verify residents and technician profiles.
3. Introduce a focused set of service categories.
4. Establish reliable booking and assignment operations.
5. Monitor service quality and customer complaints.
6. Validate repeat demand and pricing.
7. Expand to additional societies and services only after operational consistency is established.

The objective is not to launch everywhere. It is to build a service model that works reliably in one local market first.

---

🧪 Testing & Verification

Flashbook includes automated Firestore security rules tests, domain tests, Android tests, and CI verification.

Latest Reported Local Verification

Test Suite| Result
Firestore Rules Tests| 24 / 24 Passing
Security Mutation Tests| 9 / 9 Killed
CEL Expression Limit Warnings| 0
Android Unit Tests| Build Successful
Release Kotlin Compilation| Build Successful

Mutation Test Coverage

The reported mutation suite includes checks for:

- Unauthorized price changes.
- Payment status manipulation.
- Technician assignment mismatch.
- Commission manipulation.
- Discount unlock conditions.
- Campaign participation.
- Verified membership requirements.
- Verified technician requirements.
- Notification template restrictions.

These results reflect the reported local verification snapshot and do not establish complete security or production readiness.

---

⚠️ Known Limitations

Flashbook is under active development. Some security and operational controls require further hardening before production deployment.

Area| Current Status
App Check| Debug and release providers separated; release configuration remains pending
App Check Enforcement| Not yet claimed as production-enforced
Audit Logging| Client-written; requires stronger server-side guarantees
Phone Verification| Format and stored-profile matching; no SMS OTP
Payment Verification| Administrative reconciliation; no independent settlement proof
Refund Processing| Workflow-based; no automated financial settlement
Backend| Client and Firestore rules architecture; no privileged Cloud Functions layer claimed
Production Deployment| Requires Firebase configuration, security review, and release verification

App Check

The project separates debug and release implementations:

src/debug/
src/release/

The release implementation uses reCAPTCHA Enterprise.

Before enforcement:

- Configure the required site key.
- Verify release token acquisition.
- Confirm legitimate app traffic in Firebase Console.
- Verify release behavior on supported devices.
- Enable enforcement only after successful validation.

Audit Logs

Audit records are scoped and append-only at the Firestore rules level, but client-written logs are not independently tamper-proof.

Production-grade audit guarantees require trusted server-side event recording.

Phone Verification

Phone numbers are validated against stored user information and expected formats.

Actual ownership verification through SMS OTP is not currently claimed.

---

🛠️ Getting Started

Requirements

- Android Studio.
- JDK 21.
- Android SDK 37.
- Node.js 22+.
- npm.
- Git.
- Firebase project.
- Firebase Authentication with Google Sign-In enabled.
- Cloud Firestore enabled.

1. Clone the Repository

git clone YOUR_REPOSITORY_URL
cd Flashbook

Replace "YOUR_REPOSITORY_URL" with the actual repository URL.

2. Configure Firebase

1. Create or configure a Firebase project.
2. Enable Google Sign-In in Firebase Authentication.
3. Create a Cloud Firestore database.
4. Register the Android application.
5. Download "google-services.json".
6. Place it inside the app module.

app/google-services.json

3. Configure Administrator Access

Before deploying Firestore rules:

- Update the bootstrap administrator email.
- Use a verified Google account.
- Enable two-step verification.
- Review administrator delegation rules.
- Verify the intended Firebase project.

4. Install Dependencies

npm ci

5. Run Firestore Rules Tests

npm run test:rules

The test suite executes using the Firebase Emulator.

6. Run Android Unit Tests

./gradlew :app:testDebugUnitTest --no-daemon

7. Build the Debug APK

./gradlew :app:assembleDebug

Generated APK:

app/build/outputs/apk/debug/app-debug.apk

8. Compile Release Kotlin

./gradlew :app:compileReleaseKotlin

A successful compile does not by itself establish production deployment, release signing, or production App Check enforcement.

Repository Hygiene

Before publishing:

node_modules/
app/google-services.json
.env
*.jks
*.keystore

Never commit private Firebase configuration, signing keys, credentials, or secrets.

---

🔄 Continuous Integration

Flashbook uses GitHub Actions for automated verification.

Workflow:

.github/workflows/verify.yml

Rules Job

- Node.js 22.
- Java 21.
- Pinned development dependencies.
- Rules regression check against previous revision where available.
- Firestore Emulator test execution.

Android Job

- Java 21.
- Temporary CI-only Firebase resource injection when required.
- Android unit tests.
- Temporary configuration cleanup.

CI helps detect regressions in tested workflows. It does not replace production-device testing, live Firebase validation, or independent security review.

---

🗺️ Roadmap

Phase 0.1 — Core Foundation

- Android application foundation.
- Google Sign-In.
- Resident, technician, and administrator roles.
- Society verification.
- Booking lifecycle.
- Firestore security rules.
- Service catalog and packages.
- Inspection and quotation workflows.
- Payment records and reconciliation.
- Group-booking campaigns.
- Automated testing.
- CI verification.

Phase 0.2 — Production Hardening

- Production App Check enforcement.
- Server-verified audit logging.
- OTP-based phone verification.
- Stronger administrator security.
- Production Firebase configuration.
- End-to-end booking validation.
- Payment gateway integration.
- Improved error handling and operational observability.

Phase 0.3 — Local Pilot

- Technician onboarding and verification operations.
- Society-level service demand validation.
- Real booking and service-quality monitoring.
- Customer complaint resolution.
- Repeat booking analysis.
- Operational pricing validation.
- Technician performance tracking.

Future Expansion

- Society-level analytics.
- Improved notifications.
- Recurring home maintenance.
- More service categories.
- Business and commercial service bookings.
- Delivery and on-demand workforce coordination.
- Expansion beyond housing societies.
- Broader local services marketplace.
- Additional cities and markets.

Roadmap items are planned capabilities, not claims of current implementation.

---

📄 License

Private and Proprietary

All rights reserved.

No permission is granted to reproduce, distribute, modify, or commercially use this project without authorization.

---

<p align="center">
  <h3>⚡ Flashbook</h3>
  <strong>Book • Fix • Relax</strong>
  <br/>
  <i>Your Home. Our Service.</i>
  <br/><br/>
  Built with Kotlin, Jetpack Compose, and Firebase.
  <br/>
  Starting in Nanded. Building toward a more organized local services ecosystem.
</p>
