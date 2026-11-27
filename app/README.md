# Campus Bites

A Java Swing desktop marketplace for students. Browse food, sell homemade bites, reserve stock, arrange campus pickup, and pay **cash on pickup only**.

## Requirements

- JDK 21 (the Gradle toolchain uses Java 21).
- Apache NetBeans with Java/Gradle support, or a terminal.
- Internet access for the initial Gradle dependency download. Normal application data is stored locally in SQLite.

The project keeps its existing multi-project Gradle layout: the wrapper and `settings.gradle` are in the parent `GradleSwing` directory; this directory is the `app` subproject. No manually installed JAR files are required.

## School setup

Check the approved school email domain before creating accounts. The current project configuration uses `ciit.edu.ph`; change it for a different school. No student accounts are supplied.

Open `src/main/resources/campusbites.properties` in NetBeans and set `school.domains` to your actual school email domain, without `@`. For example, if student emails end with `@school.edu.ph`:

```properties
school.domains=school.edu.ph
```

Replace the example with your real school domain, save the file, then rerun the project. Gradle packages this configuration with the app, so it also applies to newly built distributions. Rebuild the distribution after changing it. No Windows environment variables are needed.

Multiple approved domains may be separated by commas. Matching uses the exact domain, case-insensitively; subdomains must be explicitly listed. If the file setting is blank, the legacy `campusbites.schoolDomains` Java property or `CAMPUS_BITES_SCHOOL_DOMAINS` environment variable is still supported as a fallback. A nonblank file setting takes precedence. Domain matching is a local registration policy; this offline version does not verify ownership by sending email or connect to a school directory. Registration remains unavailable if no domain is configured by either method.

## Open and run in Apache NetBeans

1. Choose **File → Open Project** and select the parent `GradleSwing` folder containing `settings.gradle` and `gradlew.bat`.
2. Allow Gradle project loading and dependency downloads. Make JDK 21 available in NetBeans Java Platforms.
3. Select the `app` application project and choose **Run Project**, or run its Gradle `run` task in the Gradle Tasks view.
4. The configured entry point is `com.campusbites.Main`. Create your school account on the registration tab.

The Campus Bites UI is written in ordinary Swing Java classes; edit these screens in the Java editor. It does not require the NetBeans GUI Builder to run. The unused Gradle greeting sample and its NetBeans form have been removed.

## Build and test

From this `app` directory:

```powershell
..\gradlew.bat :app:test :app:build --console=plain
..\gradlew.bat :app:run --console=plain
..\gradlew.bat :app:installDist --console=plain
```

The installed launcher is `build\install\app\bin\app.bat` with dependencies in the adjacent `lib` folder. Run with JDK 21 or newer. Keep the whole installation folder together when copying it. The test suite creates temporary SQLite databases and test school accounts; it does not populate or change your own marketplace data. Swing UI tests require an available desktop display.

## First marketplace session

1. Complete the one-time administrator setup below, then register two students using the configured school domain. New students start as buyers.
2. The prospective seller opens **Sell Food**, enters a proposed shop name, intended categories, application reason, and agreement to the marketplace rules.
3. Log out and sign in as the administrator. Open **Seller Applications**, select the pending application, and approve it. A rejection requires a reason and permits a later new application.
4. Sign in as the approved student, reopen **Sell Food**, and choose **Add Listing**. Enter a description, exact peso price, stock, category, and pickup spots. A JPG/PNG photo is optional; an original illustration appears without one. Approval is once per seller, not once per product.
5. Sign in as the other student, browse/search/filter, select a product, choose quantity/pickup, and confirm the order.
6. Switch back to the seller and progress the incoming order through Accepted, Preparing, Ready for Pickup, and Completed. Confirm the pickup date/time when prompted.
7. Use **My Orders**, **History**, **Messages**, and **Profile**. Refresh/reopen to retrieve changes made by another session on this computer.

No sample listings are inserted into a live school marketplace. Fresh installations start empty so students own all visible products. This is a local desktop application: accounts share a marketplace within the same application data directory on one computer. It does not provide a networked campus server or synchronize different computers. Do not place a live SQLite database on a network share to simulate a server.

## One-time administrator setup

From PowerShell in this `app` directory:

```powershell
..\gradlew.bat :app:run --args="--setup-admin" --console=plain
```

Choose your own administrator name, username, email, and password in the setup window. No default password or working credentials are supplied. The username is stored in the existing login-ID column; it is an administrator login identifier, not a fabricated student identity. Administrator email is explicitly entered and validated, rather than generated. Setup creates no student marketplace privileges and does not automatically sign in.

Only one administrator can exist. Repeating setup cannot create another. Public **Create account** always registers a student. After setup, use a normal NetBeans **Run Project** or `:app:run` launch and sign in using your chosen administrator username/email. Change the administrator password under **Admin Settings**, providing the current password. There is no public password reset or automatic credential recovery. Keep credentials securely; recovery requires a separately authorized local recovery procedure or restoration of a suitable backup.

The installed distribution also accepts `build\install\app\bin\app.bat --setup-admin`. Rebuild/install the distribution after source or configuration changes.

## Administrator and seller rules

- Administrator navigation: Dashboard, Students, Seller Applications, Food Listings, Orders, Activity Logs, Admin Settings, Logout.
- Students can be searched by name, ID, or email and filtered by account/seller status. Suspension requires a visible reason. Reactivation preserves seller approval.
- Administrators inspect all listings, including removed/hidden/out-of-stock records. They can hide/restore listings but cannot edit seller content, photos, prices, or stock. Hiding requires a reason shown to the seller; editing a listing cannot clear it.
- Public availability requires an active approved student seller, a seller-active listing, no administrative hiding, and positive stock. Services recheck these rules at purchase time, including from stale detail screens.
- Suspension blocks protected marketplace actions, including existing sessions at their next protected action. The restriction screen shows the reason and permits status refresh/logout.
- Suspension/hiding never automatically cancels orders or releases stock. Active sellers can fulfill existing orders for hidden listings; suspended sellers must first be reactivated. Active buyers can cancel their own eligible Pending orders even when the seller is suspended.
- Existing conversations remain recorded. Active students can message suspended counterparts; suspended accounts cannot read/send until reactivated. Counterpart contact summaries do not expose private suspension reasons.
- Administrators have read-only order monitoring and no fulfillment, purchasing, or student messaging override.
- Pending applications may be reviewed while the applicant is suspended. Approval does not reactivate that account. Rejected applications and earlier decisions remain recorded; one Pending application per student is enforced in SQLite.
- Approval/rejection, hiding/restoration, and suspension/reactivation commit together with an activity log. Logs have no ordinary edit/delete controls and never include passwords or password hashes.
- Dashboard students/verified sellers include suspended accounts; Pending applications include suspended applicants. Available listings use the complete availability rule. Pending/Completed order counts retain orders affected by restrictions.
- Profile **Current listings** counts seller-active records, including hidden or out-of-stock records. Purchase/sale activity includes all recorded statuses; these are not revenue figures.

## Version 2 upgrade, backups, and recovery

This is an additive update of the existing app. Version-1 tables and marketplace records are retained. On the first launch of the upgraded application, schema version 1 is upgraded transactionally to version 2. Fresh databases follow the same original v1 creation then v2 additions. Unsupported newer schema versions are rejected.

Before migrating an existing v1 database, the app creates a consistent SQLite snapshot using `VACUUM INTO`, checks integrity/foreign keys and row counts, and copies managed/referenced images into a unique `backups/before-v2-...` folder **inside the application data folder**. `manifest.properties` records checksums and external image mappings. Missing/unreadable referenced images or unsupported linked image directories block migration with an explanation. Keep the original image paths accessible until the upgrade is complete.

Students owning any existing listing, including removed and zero-stock listings, receive one legacy-approved seller profile. Students without listings remain buyers. No historical application or reviewer is fabricated. Legacy profiles use `source=LEGACY`, blank unknown shop names, and the actual migration grant timestamp; the UI supplies a display fallback. Reopening v2 does not repeat this backfill.

New structures are `seller_profiles`, `seller_applications`, `seller_application_categories`, and `admin_logs`; users gain role/restriction fields and products gain independent hiding fields. Single-administrator and single-Pending-application uniqueness, status/reason constraints, foreign keys, and service authorization protect the workflow. Existing password hashes, IDs, order snapshots/totals, messages, reservations, and product ownership remain unchanged.

For a manual backup, close every app instance and back up the **entire** data folder. Never discard SQLite journal/WAL files or copy only a live main database file as a backup. The automatic SQLite snapshot accounts for committed WAL data, but closing the application for an operator backup also makes image copying predictable.

Recovery procedure:

1. Close the app and retain the failed/upgraded data folder intact.
2. Restore the verified backup to a separate empty recovery folder. Follow its manifest to restore any external-image paths, or copy those referenced images to their original locations with explicit authorization.
3. Validate database integrity, schema version, row counts, and image access before reuse. Use the application version matching the backup; a v1 executable cannot open a v2 database.
4. To test recovery without overwriting the original folder, launch with `-PdataDir=D:\CampusBitesRecovery` (substitute the actual recovery directory). An upgraded executable will back up and migrate a restored v1 copy again.

No automatic database reset, permanent record deletion, or destructive recovery is provided. Backups contain private account data and should not be shared or committed.

## Storage and business rules

- Default data folder: `.campus-bites` inside the current operating-system user's home folder.
- Database: `campusbites.db`; managed photo copies: `images` inside that folder.
- Override using `CAMPUS_BITES_DATA_DIR` or Gradle `-PdataDir=D:\CampusBitesData`. Keep this folder outside Gradle build outputs.
- Back up the entire data folder while the application is closed. Photos remain available even if the original uploaded files move.
- Passwords use PBKDF2-HMAC-SHA256 with per-account random salts. No plaintext passwords are saved.
- Prices use integer centavos. Orders reserve stock atomically when placed. Pending cancellations and rejections restore stock once; acceptance never deducts it again.
- Listing edits check the stock originally displayed by the form. If orders or another edit changed it, reopen the listing before saving so reservations are preserved.
- Buyers may cancel only Pending orders. Only the listing seller may accept/reject and advance the seller workflow.
- Listing removal is a soft removal; transaction records preserve product names, images, quantities, and prices from purchase time.
- Messages are queried only between the signed-in user and the selected participant. Use explicit Refresh; no external chat/network service is used.
- Database initialization uses SQLite `user_version` for schema migrations and enables foreign-key checks on every connection.
- Profile activity counts include all recorded purchases/sales, including rejected or cancelled orders.

## Code map

`com.campusbites.Main` starts the application. `database` owns schema/connection initialization, `dao` contains SQL, `model` contains immutable records and statuses, `service` enforces validation and marketplace rules, `util` handles password hashing, and `ui` contains the desktop screens and reusable components. Blocking database, hashing, and image work runs through `SwingWorker`.

## Design reference

The desktop uses the supplied written Campus Bites palette: cream backgrounds, yellow actions, orange-red prices, dark outlines, rounded white cards, and blue pickup information. Original Java-painted food illustrations work offline, and SansSerif is the bundled-platform font fallback. The referenced `CampusBites UI Mockup.pdf` was not available in the workspace; visual fidelity to that PDF has not been verified.

## Upgrade verification

The approved incremental upgrade retains the existing Swing application and marketplace workflows. Automated coverage includes original marketplace regressions, role/session checks, administrator setup/moderation, application races, audit rollback, actual v1 migration fixtures, backup/image preservation, stale listing edits, password-hash compatibility, and complete buyer/seller/administrator desktop interaction. Run the commands above for current results; the HTML test report is `build/reports/tests/test/index.html`. Generated screenshots are under `build/reports` after testing and cover the minimum window size plus larger shell layouts.

Migration and restart are tested on disposable copies with legacy-field preservation checks. Do not distribute a personal data folder or development backup with the source. No administrator is created until you explicitly complete setup with chosen credentials.

NetBeans compatibility is provided through the unchanged Gradle project/entry point and verified build tasks; native IDE menu interaction was not automated. Display scaling beyond the current desktop environment remains a manual check. This remains a local classroom demonstration, not a network service or a system protected against someone directly modifying its SQLite/source files.

## Repository preparation

Use the **parent folder containing `settings.gradle` and the Gradle wrapper** as the repository root. Publishing only `app` omits required build files.

Include these source/build inputs:

- Root `settings.gradle`, `gradle.properties`, `.gitignore`, and `.gitattributes`.
- `gradlew`, `gradlew.bat`, and `gradle/`, including `gradle/wrapper/gradle-wrapper.jar` and the version catalog.
- `app/build.gradle`, `app/.gitignore`, `app/README.md`, `app/src/`, and the development checklists in `app/tasks/`.

Review the school domain before publishing. It is a school policy setting, not a password. Do not add working accounts or administrator credentials to the source.

The ignore rules exclude build output, Gradle caches, local database/journal files, development backups, and common local credential files. Keep custom data folders outside the checkout. Git ignore rules do not remove files already tracked in a repository: review the complete staged-file list before any commit, especially databases, uploaded food photos, backups, test screenshots, and unrelated folders beside `app`. Keep the wrapper JAR; it is required build tooling.

Before publishing, run the tests/build and `:app:installDist`, review the diff and staged file list from the repository root, and check that a fresh checkout includes the wrapper and starts with an empty local data folder. No repository, commit, remote, or push is created by the application.
