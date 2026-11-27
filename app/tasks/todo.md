- [x] Put the Swing form and its Java class in the application package.
- [x] Connect App.main to the Swing startup method.
- [x] Run the Gradle tests and verify the window and greeting dialog.

## Review
App.main now opens NewJFrame through its existing Swing startup code. The Java class and NetBeans form are together in com.example.GradleSwing.

Verification: Gradle :app:test and :app:classes passed. A runtime Swing check launched App.main, clicked Show Message, confirmed the JOptionPane message was "hello world", and closed the test windows.

## Campus Bites implementation plan

Current repository cleanup and verification: see [finalization checklist](finalization.md). Administrator/seller-verification/UI upgrade: see [approved upgrade checklist](upgrade.md). Original checklist and historical results below are retained as development history.

### App-local school domain configuration
- [x] Read the school domain from a bundled properties file, retaining legacy environment configuration as a fallback.
- [x] Update setup messages and instructions to point to the file.
- [x] Verify backend compilation and configuration loading (CONFIG_FILE_PASS using an isolated campus.test resource).
- [x] Rerun the JUnit suite: configuration tests pass in the finalization run (48 total tests). Earlier Gradle network restrictions were resolved through the environment's automatic approval review.

Status: Implementation and available verification complete using the written design specification; the PDF is unavailable.

### Design and project constraints
- Keep the existing Gradle multi-project structure and wrapper. Make com.campusbites.Main the application entry point and use a JDK 21 toolchain.
- Preserve existing sample files. Add the marketplace under com.campusbites with separate model, database, dao, service, ui, and util packages.
- Use Swing, SQLite JDBC, FlatLaf, and JUnit. Use built-in PBKDF2 password hashing with a unique random salt per account.
- Use one JFrame with CardLayout, a 220px sidebar, and the specified Campus Bites palette. Target 1280x800 and support 1024x650.
- Store the database and managed image copies in a configurable application data directory outside build outputs.
- Require an approved email-domain configuration before registration; do not invent a school domain. Keep tests isolated using a configured test domain.
- Deduct stock atomically on placement; restore it exactly once for Pending cancellations or rejections. Soft-remove listings and preserve order snapshots.
- Perform database, password hashing, and image work off the Event Dispatch Thread. Update Swing controls on that thread.
- The referenced PDF is not present in the app workspace. Obtain it or confirm use of the written visual specification before assessing mockup fidelity.

### Phase 1: Project setup and design system
- [x] Configure dependencies, JDK, and Main; create a reusable theme, rounded components, main window, and background-task/error helpers.
- [x] Verify Gradle compilation and startup at both supported window sizes.

### Phase 2: Database and authentication
- [x] Implement versioned schema initialization, foreign keys, DAOs, account validation, password hashing, and session handling.
- [x] Build login and registration screens with approved school-domain enforcement.
- [x] Test registration, duplicates, invalid input, correct/incorrect login, hashing, and persistence after reopening the database.

### Phase 3: Main desktop interface
- [x] Implement sidebar, header, notification information, profile access, and CardLayout navigation.
- [x] Verify navigation and logout, including clearing account-specific screen state.

### Phase 4: Marketplace
- [x] Implement product cards, responsive scrollable grid, search by food/seller, category filters, empty states, and food details.
- [x] Verify search/filter results, active/in-stock visibility, supported pickup spots, quantity bounds, and exact centavo totals.

### Phase 5: Seller functions
- [x] Implement seller listings, reusable add/edit form, validated photo upload/preview, managed images, and confirmed soft removal.
- [x] Test listing creation/edit/removal, owner authorization, invalid prices/stock, image validation, and database persistence.

### Phase 6: Orders and stock
- [x] Implement placement confirmation, atomic reservations, purchase tracking, cancellation, incoming orders, seller transitions, and pickup-time confirmation.
- [x] Test all transitions, authorization, self-order prevention, insufficient/concurrent stock, exactly-once restoration, and orders surviving listing removal.

### Phase 7: History, messaging, and profile
- [x] Implement purchases/sales history, date sorting, status filters, details, participant-only conversations with refresh/replies, profile counts, and display-name editing.
- [x] Test two-account messaging, conversation access, history preservation, profile validation/counts, and account switching.

### Phase 8: Final verification and delivery
- [x] Run the complete Gradle test suite and distribution build; verify fresh installation and restart persistence.
- [x] Exercise buyer/seller workflows with two test accounts; inspect desktop layout, scrolling, errors, image fallback, and window resizing.
- [x] Write README instructions for school-domain configuration, data storage, NetBeans opening/running, Gradle commands, and the supported workflow.
- [x] Record completed verification and any material limitations here. Do not claim PDF fidelity until the reference has been inspected.

### Review
Final command passed: `..\gradlew.bat :app:test :app:build :app:installDist --console=plain --no-daemon`. All 17 tests passed with zero failures, errors, or skips. ZIP/TAR distributions and the installed Windows launcher were generated. No Git repository exists in this workspace, so a comparison against a main branch is unavailable.

Implemented the full local desktop workflow. Fifteen real SQLite integration tests cover authentication, ownership, listing lifecycle, search/categories, exact totals, stock concurrency/restoration, order transitions, historical snapshots, messages, profile, images, and restart persistence. The desktop smoke test exercises actual buyer and seller controls including login, purchase confirmation, messages, profile edit, logout/account switching, listing create/edit/remove, and all seller order transitions. The original sample test is retained.

Visual QA generated seven screenshots under build/reports; inspected both marketplace window sizes plus authentication, details, listing form, order details, and seller dashboard at minimum size. Fixed grid clipping and kept order/save actions visible. Launched com.campusbites.Main using installed distribution libraries and confirmed the authentication window appeared (CAMPUS_BITES_STARTUP_PASS).

Limitations: PDF was not supplied, so PDF visual fidelity is unverified. School email domains require configuration. Tests use isolated accounts; no demo accounts are inserted into live data. This is one local SQLite marketplace and does not synchronize different computers. Java-built screens are edited as Java source, while original NetBeans sample/form files remain preserved. Native NetBeans menu interaction has not been automated; the Gradle tasks used by NetBeans are verified.
