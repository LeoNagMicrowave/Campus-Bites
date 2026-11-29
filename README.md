# Campus Bites

Campus Bites is a Java Swing desktop marketplace for students to buy and sell food, reserve stock, and arrange campus pickup. Payment is **cash on pickup**.

The app uses a local SQLite database. Accounts share a marketplace when they use the same data folder on one computer; separate computers do not synchronize.

## Requirements

- JDK 21 for the configured Java toolchain.
- Apache NetBeans with Java and Gradle support, or a terminal.
- Internet access for the initial Gradle and dependency downloads.
- A desktop display for the application and Swing UI tests.

Dependencies are managed by Gradle; no manual JAR installation is required.

## Quick start

Run all commands below from the **repository root**, the folder containing `settings.gradle`, `gradlew.bat`, and `app/`. The folder may be named `Campus Bites`; the internal Gradle project name remains `GradleSwing`.

### 1. Configure school registration

Edit `app/src/main/resources/campusbites.properties`:

```properties
school.domains=ciit.edu.ph
```

The bundled value is `ciit.edu.ph`. Confirm it is correct for your school before registering accounts. For another school, replace it with the actual email domain, without `@`. Separate multiple domains with commas.

Matching is exact and case-insensitive; list subdomains separately. Save and rerun the app after changing the file. Rebuild any distribution to include the new setting. Windows environment changes are unnecessary.

If this setting is blank, the app falls back to the `campusbites.schoolDomains` Java property, then `CAMPUS_BITES_SCHOOL_DOMAINS`. Registration requires a configured domain. Domain filtering does not verify email ownership or connect to a school directory.

### 2. Create the administrator

In PowerShell:

```powershell
.\gradlew.bat :app:run --args="--setup-admin" --console=plain
```

Enter your chosen administrator name, username, email, and password in the setup window. There are no default credentials. Only one administrator can be created, and public registration always creates student accounts.

After setup, close the app and launch normally:

```powershell
.\gradlew.bat :app:run --console=plain
```

On Linux, use `./gradlew` in place of `.\gradlew.bat`:

```bash
./gradlew :app:run --console=plain
```

Gradle and the generated Linux launcher set `_JAVA_AWT_WM_NONREPARENTING=1` to prevent blank Swing windows on window managers such as niri. Close any already running instance before relaunching.

Sign in using the administrator username or email. Change the password under **Admin Settings**, using the current password. There is no public password reset or automatic credential recovery.

### 3. Try the marketplace

1. Register two student accounts using the configured school domain.
2. As the prospective seller, open **Sell Food** and submit a seller application.
3. Sign in as the administrator and approve it under **Seller Applications**.
4. As the approved seller, open **Sell Food**, choose **Add Listing**, and enter the description, peso price, stock, category, and pickup spots. A JPG or PNG photo is optional.
5. As the other student, browse or search for food, choose a quantity and pickup spot, and confirm the order.
6. As the seller, progress the order through **Accepted**, **Preparing**, **Ready for pickup**, and **Completed**, confirming pickup date/time when prompted.
7. Use **My Orders**, **History**, **Messages**, and **Profile** to track activity. Refresh or reopen screens to retrieve changes made in another local session.

Fresh data folders contain no demo accounts, administrator credentials, or sample listings. Seller approval applies to the seller, rather than each individual listing. Rejected applicants can submit a new application.

## Demo data

For presentations, create a separate demo marketplace with placeholder students, eight listings, orders in every stage and a few conversations:

```bash
./gradlew :app:seedDemo
./gradlew :app:run -PdataDir=$HOME/campus-bites-demo --console=plain
```

Every demo account's password is `password123`: `admin`, `shan@ciit.edu.ph` (buyer), `ria@`, `bea@`, `carlo@`, `mika@` (sellers) and `josh@` (pending seller application). The demo uses its own folder, so your real marketplace is untouched. To start over, delete `~/campus-bites-demo` and run `seedDemo` again; `-PdataDir=<empty folder>` picks a different folder.

To show food photos, put JPG or PNG files named after the listings in a folder and pass it with `-Pphotos=<folder>`: `chicken-adobo-rice`, `pancit-canton`, `pork-siomai`, `turon`, `banana-cue`, `iced-spanish-latte`, `calamansi-juice`, `leche-flan` (for example `turon.jpg`). Sellers can also add or change a photo at any time from Sell food → Edit → Add a photo.

## Open in NetBeans

1. Choose **File > Open Project** and select the repository root containing `settings.gradle`.
2. Allow Gradle loading and dependency downloads. Make JDK 21 available in **Java Platforms**.
3. Select the `app` project and choose **Run Project**, or run its Gradle `run` task.

The entry point is `com.campusbites.Main`. Campus Bites screens are ordinary Swing Java classes edited in the Java editor.

## Build, test, and distribute

From the repository root:

```powershell
.\gradlew.bat :app:test :app:build --console=plain
.\gradlew.bat :app:installDist --console=plain
```

From the `app` folder, use `..\gradlew.bat` instead.

- Test report: `app/build/reports/tests/test/index.html`.
- Distribution archives: `app/build/distributions/`.
- Installed Windows launcher: `app/build/install/app/bin/app.bat`.
- Installed Linux launcher: `app/build/install/app/bin/app` (generate with `./gradlew :app:installDist`).
- Installed dependencies: `app/build/install/app/lib/`.

Run the launcher with Java 21 available, and keep the entire installed `app` folder together when copying it. The installed launcher also accepts `--setup-admin`.

Tests use temporary databases and test accounts rather than your marketplace data. Coverage includes authentication, listing and order workflows, stock concurrency, seller applications, administration, migration, backups, and desktop interactions. Swing tests require a display; generated screenshots are under `app/build/reports/`. Run the commands above for current results.

## Data and configuration

The default data folder is `.campus-bites` under the current operating-system user's home directory. It contains `campusbites.db` and managed photo copies in `images/`.

To use a separate data folder through Gradle:

```powershell
.\gradlew.bat :app:run "-PdataDir=D:\CampusBitesData" --console=plain
```

The app also accepts `CAMPUS_BITES_DATA_DIR`, including when using the installed launcher. Keep custom data folders outside the checkout and build outputs.

Passwords are stored as PBKDF2-HMAC-SHA256 hashes with individual random salts. Uploaded photos are copied into managed storage so moving the original upload does not break them.

## Marketplace and administration rules

- Prices use integer centavos. Placing an order reserves stock atomically.
- Buyers can cancel only Pending orders. Pending cancellation or seller rejection restores stock exactly once.
- Only the listing seller can accept, reject, or advance an order. Acceptance does not deduct stock again.
- Listing edits reject stale stock values if an order or another edit changed stock while the form was open.
- Removing a listing preserves order history and purchase-time product snapshots.
- Public listings require an active, approved seller, a seller-active listing, no administrator hiding, and positive stock.
- Administrators review seller applications, suspend/reactivate students, hide/restore listings, monitor orders, and inspect activity logs. Suspension, hiding, and application rejection require reasons.
- Administrators cannot edit seller content or stock, fulfill orders, purchase food, or use student messaging.
- Hiding or suspension does not automatically cancel orders or release stock. Active sellers may fulfill orders for hidden listings; suspended sellers must be reactivated first.
- Buyers may cancel eligible Pending orders even when the seller is suspended. Suspended users cannot perform protected marketplace actions.
- Existing conversations remain recorded. Active students may message suspended counterparts; suspended accounts cannot read or send messages until reactivated.
- Moderation changes and their audit entries commit together. Logs contain no passwords or password hashes.
- Profile listing counts include seller-active hidden and out-of-stock listings. Purchase/sale counts include all recorded order statuses.

## Backups and upgrades

For a manual backup, close **every app instance** and copy the **entire data folder**, including photos and any SQLite journal/WAL files. Keep backups private.

On the first launch against a version-1 database, the app:

1. Creates a consistent SQLite snapshot using `VACUUM INTO`.
2. Checks database integrity, foreign keys, and row counts, and copies managed/referenced images.
3. Saves the snapshot and a checksum manifest in `backups/before-v2-...` inside the data folder.
4. Upgrades the schema transactionally to version 2.

Missing or unreadable referenced images and unsupported linked image directories block migration with an explanation. Keep original image paths accessible until the upgrade finishes.

Existing users who own any listing, including removed or zero-stock listings, receive legacy seller approval. Other students remain buyers. Existing accounts, password hashes, orders, messages, and ownership are retained. Newer unsupported schema versions are rejected.

To rehearse recovery, retain the original data folder and restore a verified backup into a separate empty folder. Follow its manifest for external-image paths, then validate database integrity, schema version, row counts, and images. Use an application version compatible with that schema.

For example, launch a restored copy from the repository root:

```powershell
.\gradlew.bat :app:run "-PdataDir=D:\CampusBitesRecovery" --console=plain
```

The upgraded app will back up and migrate a restored version-1 copy again. There is no automatic reset or destructive recovery command.

## Project structure

```text
Campus Bites/
|-- README.md
|-- settings.gradle
|-- gradle.properties
|-- gradlew
|-- gradlew.bat
|-- gradle/
|   |-- libs.versions.toml
|   `-- wrapper/
`-- app/
    |-- build.gradle
    |-- src/main/java/com/campusbites/
    |   |-- Main.java
    |   |-- database/
    |   |-- dao/
    |   |-- model/
    |   |-- service/
    |   |-- ui/
    |   `-- util/
    |-- src/main/resources/campusbites.properties
    |-- src/test/java/com/campusbites/
    `-- tasks/
```

The `database` and `dao` packages manage persistence; `model` defines records and statuses; `service` enforces marketplace rules; `ui` contains Swing screens; and `util` handles configuration and password hashing. Blocking database, image, and hashing work runs through `SwingWorker`.

Development history and verification notes are in `app/tasks/todo.md`, `app/tasks/upgrade.md`, and `app/tasks/finalization.md`.

## Repository contents and limitations

Keep the root Gradle files, wrapper scripts, `gradle/` directory (including the wrapper JAR and version catalog), and `app/` source files together. Publishing only `app/` omits required build inputs.

Review the configured school domain before sharing. Exclude local databases, uploaded photos, backups, credentials, Gradle caches, and build outputs. Ignore rules do not untrack files already committed.

This is a local classroom application with no campus server, cross-computer synchronization, email verification, or online payment. Do not use a shared network SQLite file as a substitute for a server.

The referenced `CampusBites UI Mockup.pdf` was unavailable, so fidelity to that reference is unverified. Native NetBeans menu operation and display scaling beyond the tested desktop environment remain manual checks.
