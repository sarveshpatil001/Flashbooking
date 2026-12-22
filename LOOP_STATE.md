# Flashbook Loop State

## Environment Facts (confirmed Iteration 0)
- Node.js: `v22.24.0`, npm: `10.9.9`, Java: OpenJDK `21.0.13.1`
- Firebase CLI: `15.38.1` (`/usr/local/bin/firebase`)
- Global `@firebase/rules-unit-testing`: `5.0.1` (`NODE_PATH=/usr/local/lib/node_modules`)
- `package.json`: pinned `firebase-tools@15.38.1`, `@firebase/rules-unit-testing@5.0.2`, `firebase@12.19.0`
- Git: **NOT a git repository** (`fatal: not a git repository`). Cannot run `git commit`; all iteration history tracked here.
- `app/google-services.json`: present locally in workspace (**do NOT commit** — also not listed in `.gitignore`). CI workflow generates temporary `default_web_client_id` XML only when absent.
- Live deploy: **disabled** per prompt hard rule ("Do not deploy, edit signingConfigs, or commit keys or google-services.json").

## Owner Decisions (locked)
- D1 Only admin-VERIFIED residents can book or join drives: **YES**
- D2 Paid Firebase Blaze plan / Cloud Functions allowed: **NO**
- D3 Customer may cancel a SCHEDULED job: **YES**
- D4 Phone number required before booking: **YES**
- D5 UPI ID shown to customers: **[blank = skip]**

## Baseline (Iteration 0)
- `package.json` created with exact requested versions and `test:rules` script.
- `.github/workflows/verify.yml` created (Java 21, `rules` job with `red-check` step, `app` job with temp `default_web_client_id`).
- Rules baseline: **11/11 pass** (`firebase emulators:exec --only firestore --project demo-no-project "NODE_PATH=/usr/local/lib/node_modules node --test firestore.test.js"` -> `EXIT=0`, `duration_ms 8550.009749`).
- App baseline: `./gradlew :app:testDebugUnitTest` -> `BUILD SUCCESSFUL in 33s` (1 pre-existing deprecation warning on `createComposeRule`).

## Backlog
| ID | Status | Attempts | Proof | Files |
|----|--------|----------|-------|-------|
| A1 | DONE | 1 | RED: `Null value error. for 'get' @ L690` (11/12); GREEN: `tests 12, pass 12, fail 0` (also hardened `canGetMissingComplaint` slice guard) | firestore.rules, firestore.test.js |
| A2 | DONE | 1 | RED: `Expected request to fail, but it succeeded.` (`firestore.test.js:1441`); GREEN: `tests 13, pass 13, fail 0` & `:app:testDebugUnitTest` `BUILD SUCCESSFUL in 28s` | firestore.rules, CatalogRepository.kt, firestore.test.js |
| B1 | DONE | 1 | RED: tests 9 & 14 failed (`Expected request to fail, but it succeeded.`); GREEN: `tests 14, pass 14, fail 0`, ZERO CEL/limit errors | firestore.rules, firestore.test.js |
| B2 | DONE | 1 | RED: test 15 failed (`Expected request to fail, but it succeeded.`); GREEN: `tests 15, pass 15, fail 0`, `ZERO_CEL_ERRORS`, `:app:testDebugUnitTest` `BUILD SUCCESSFUL in 38s` | firestore.rules, Models.kt, CustomerScreens.kt, firestore.test.js |
| B3 | DONE | 2 | RED: test 16 failed (`Expected request to fail, but it succeeded.`); ATTACK caught same-batch book+leave bypass (`exists`/`!exists`); fixed with `existsAfter`/`!existsAfter`; GREEN: `tests 16, pass 16, fail 0`, `ZERO_CEL_ERRORS`, `:app:testDebugUnitTest` `BUILD SUCCESSFUL in 30s` | firestore.rules, BookingRepository.kt, CampaignRepository.kt, firestore.test.js |
| B4 | DONE | 1 | RED: test 17 failed (`Expected request to fail, but it succeeded.`); GREEN: `tests 17, pass 17, fail 0`, `ZERO_CEL_ERRORS`, `:app:testDebugUnitTest` `BUILD SUCCESSFUL in 31s` | firestore.rules, CatalogRepository.kt, AdminDialogs.kt, firestore.test.js |
| B5 | DONE | 1 | PARTIAL (trustworthy audit trail needs server). RED: test 18 failed (`Expected request to fail, but it succeeded.`); GREEN: `tests 18, pass 18, fail 0`, `ZERO_CEL_ERRORS`, `:app:testDebugUnitTest` `BUILD SUCCESSFUL in 24s` | firestore.rules, AdminScreens.kt, firestore.test.js |
| B6 | PARTIAL | 1 | `:app:testDebugUnitTest :app:compileReleaseKotlin` -> `BUILD SUCCESSFUL in 34s` (variant source sets `src/debug` + `src/release`, synchronous `.commit()`, no debug SDK in release). **PARTIAL until a release build gets an App Check token.** | app/src/debug/java/com/example/AppCheckHelper.kt, app/src/release/java/com/example/AppCheckHelper.kt, MainActivity.kt |
| C1 | DONE | 1 | RED: test 19 failed (`Expected request to fail, but it succeeded.`); GREEN: `tests 19, pass 19, fail 0`, ZERO CEL/limit errors, `:app:testDebugUnitTest` `BUILD SUCCESSFUL in 47s`; ATTACK tightened `isValidPhone` against spaces/dashes-only (residual: self-declared phone without paid SMS OTP, D2=NO) | firestore.rules, Validators.kt, Models.kt, BookingRepository.kt, FlashbookViewModel.kt, FlashbookApp.kt, CustomerScreens.kt, BookingDetailSheet.kt, TechnicianScreens.kt, firestore.test.js |
| C2 | DONE | 1 | RED: test 20 failed (`PERMISSION_DENIED` on tech profile phone update @ L541); GREEN: `tests 20, pass 20, fail 0`, ZERO CEL/limit errors, `:app:testDebugUnitTest` `BUILD SUCCESSFUL in 33s` | firestore.rules, Models.kt, Validators.kt, CatalogRepository.kt, BookingRepository.kt, FlashbookViewModel.kt, AdminDialogs.kt, AdminScreens.kt, FlashbookApp.kt, BookingDetailSheet.kt, FlashbookUiRobolectricTest.kt, firestore.test.js |
| C3 | DONE | 1 | RED: test 21 failed (`PERMISSION_DENIED` on customer SCHEDULED cancel); GREEN: `tests 21, pass 21, fail 0` (note: emulator logs `maximum of 1000 expressions` on 21 denied `bookings` update probes across the 3 `allow update` clauses; all allowed updates succeed), `:app:testDebugUnitTest` `BUILD SUCCESSFUL in 31s` | firestore.rules, BookingStateMachine.kt, BookingRepository.kt, TechnicianScreens.kt, BookingDetailSheet.kt, AdminScreens.kt, firestore.test.js |
| C4 | DONE | 1 | Material 3 DatePickerDialog + 5 time-window FilterChips replacing free text; `SlotFormatter` UTC unit tests + C3 state machine tests pass (`:app:testDebugUnitTest` `BUILD SUCCESSFUL in 24s`) | Validators.kt, CustomerScreens.kt, FlashbookDomainTest.kt |
| C5 | DONE | 1 | `runWithOfflineTimeout` (10s) unlocks busy, posts non-error saved-will-sync message, guards duplicate taps for 60s, keeps dialogs open until server ack; unit test passes (`:app:testDebugUnitTest` `BUILD SUCCESSFUL in 23s`) | Validators.kt, FlashbookViewModel.kt, FlashbookDomainTest.kt |
| C6 | DONE | 1 | RED: test 22 failed (`PERMISSION_DENIED` on tech cash confirmation @ L895); GREEN: `tests 22, pass 22, fail 0`, `:app:testDebugUnitTest :app:compileReleaseKotlin` `BUILD SUCCESSFUL in 50s` (D5 blank = no UPI ID displayed) | firestore.rules, Models.kt, Validators.kt, BookingRepository.kt, FlashbookViewModel.kt, BookingDetailSheet.kt, FlashbookApp.kt, FlashbookDomainTest.kt, firestore.test.js |

## Old Tests I Changed and Why
- `B1` (`firestore.test.js:981`, expected flip per spec): flipped Alice's free-text `"Customer Note" / "Thanks for completing the job."` notification from `assertSucceeds` to `assertFails`, and added template twin `notif_ok_tpl` (tech sending `"FB-2026-8888: Completed"` / `"Your booking status updated to Completed."`).
- `B2` (D1 precondition — VERIFIED membership required to book/join drives; no assertions deleted or flipped): seeded VERIFIED `society_memberships` for Alice in tests 4 (`A-402`), 5 (`B-104`), 7 (changed seeded `PENDING` -> `VERIFIED`, `A-402`), 10 (`A-101`), 12/A1 (`A-402`), and 14/B1 (`A-402`).
- `B3` (doc ID rename per spec; no assertions deleted or flipped): renamed `"bk_fixed"` in test 5 (`firestore.test.js:646-679`) to `"camp_ac_summer_" + CUSTOMER_UID`.
- `B4` (verified technician precondition; no assertions deleted or flipped): added `seedVerifiedTech()` helper and called it in tests 4, 5, 9, 12/A1, and 14/B1.
- `C1` (D4 precondition — valid customerPhone matching `users/{uid}.phone` required to create bookings; no assertions deleted or flipped): seeded `users/CUSTOMER_UID` with `phone: "+919876543210"` and added `customerPhone: "+919876543210"` to booking-create payloads in tests 4, 5, 10, 14/B1, 15/B2, and 16/B3.
- `C2` (lambda arity only; no assertion changed): added ignored 7th `phone` parameter to `onEditTechnician` lambda in `FlashbookUiRobolectricTest.kt:344`.
- `C6` (single-use `upi_references` precondition; no assertions deleted or flipped): wrapped valid `UPI_REF` payment creates in tests 6 (`bk_pay`, `UTR12345`) and 9 (`bk_sec`, `UTR998877`) inside write batches claiming `upi_references/{ref}`.

## Questions for Owner / Remaining Steps Before Rollout
- Note: `app/google-services.json` is not in `.gitignore`. Add it to `.gitignore` before pushing to GitHub.
- For App Check enforcement (B6): add `recaptcha_site_key` string resource in `res/values/strings.xml` from Google Cloud Console (reCAPTCHA Enterprise Android key) before enforcing App Check in Firebase Console.
- Enable 2-Step Verification on bootstrap admin Gmail (`sarveshpatil837@gmail.com`).
- Publish updated `firestore.rules` to database `ai-studio-android-flashboo-413659e9-511a-4a6f-9c73-8e400bed707c` together with the matching new app build (C1/C6/B2/B3/B4 introduce breaking rules for old builds).
- Residual non-Blaze notes (`D2 = NO`): audit trail is PARTIAL (client-written), phone numbers are self-declared without SMS OTP.
- **Verification pass (Steps 1–7)**:
  - Step 1 (Hollow tests fixed with allowed twins): `bk_early_disc` & `bk_no_part` (Test 5), 3 UPI payment denies (`bk_pay`, Test 6), complaint tech misattribution (`bk_sec`, Test 9), non-zero commission (`bk_sec`, Test 9), `bk_closed_camp` (Test 10), post-cash-confirm mutation (Test 22 / C6).
  - Step 2 (Mutation check): `MUTATIONS_KILLED=9/9`, `ORIG_SHA256 = RESTORED_SHA256 = 3e5dfbcd792047650612beb9d10a08ad87b3df7ccab1f560bee56ecb90b3f283`, `HASH_MATCH=True`.
  - Step 3 (1000 expressions): merged 3 `allow update` clauses on `/bookings/{bookingId}` into 1 identity-first ternary with `let` bindings (`resource != null` first); dropped from `21` to `0` (`1000_EXPR_COUNT=0`).
  - Step 4 (C6b): proved denied — changing payment to used UPI ref (with & without claim batch, same user & other user), lowercase `utr555666`, spaced `"UTR 555666"` / `" UTR555666 "`, orphan `upi_references` claim without payment — each with allowed twin.
  - Step 5 (CI & `package.json`): pinned `package.json` + `package-lock.json` + `.github/workflows/verify.yml` with zero `NODE_PATH` refs; `env -u NODE_PATH npm run test:rules` -> `tests 24, pass 24, fail 0, EXIT=0, 1000_EXPR_COUNT=0`. **Waiting on owner for original `firestore.rules` to run red-check** (no git repo or backup on disk).
  - Step 6 (Legacy no-phone): Test 24 (`Legacy bookings and technicians without phone still work`) passed — admin assign/update, tech lifecycle, customer cash payment + tech cash confirm, customer cancel + template notification all pass without `phone`/`customerPhone`/`technicianPhone`.
  - Step 7: `B6` marked `PARTIAL` until a release build obtains an App Check token.

