# Repository finalization

- [x] Audit existing code and fix concrete correctness/resource issues.
- [x] Harden password-hash parsing while preserving existing credentials.
- [x] Prepare portable build instructions and protect local data from Git.
- [x] Run regression tests, build, and distribution checks.
- [x] Identify obsolete files and obtain approval before each deletion.
- [x] Delete only the four approved greeting-sample files and update documentation.
- [x] Rerun tests/build and verify packaged output excludes the removed sample.

No commits, pushes, database resets, or live-data migrations are authorized by this checklist.

## Review

Fixed a stale listing-edit bug that could return reserved stock to availability. Edits now require the originally displayed stock and reject stale saves inside the existing transaction. Added regression coverage, including cancellation after a fresh edit.

Password verification now rejects malformed, oversized, and excessive-iteration records before key derivation while retaining the existing hash format. Reused the secure random generator. Added legacy-vector, wrong-password, salt, and corrupt-record tests. JDBC setup/binding failures now close resources and preserve original exceptions. Seller-status navigation reads only the latest application summary instead of every application and category.

Removed obsolete Gradle sample comments, corrected school-domain documentation, made administrator setup instructions portable, and documented the required parent repository root and publishing inputs. Git ignore checks used an isolated bare repository under ignored `build/`; no project repository, staging, commit, remote, or push was created. Eight representative private/output paths were confirmed ignored; source and Gradle wrapper inputs remained visible. No live application data was changed by this finalization task.

Validation: `..\gradlew.bat :app:test :app:build :app:installDist --console=plain --no-daemon --warning-mode=all` succeeded. **48 tests, zero failures/errors/skips**; no build warnings reported. ZIP/TAR distributions and installed launcher were generated. Verified the application JAR includes Main and school configuration and contains no database files. There is no main branch/repository against which to compare a Git diff. Native NetBeans menus and additional display scaling remain manual checks.

The user explicitly approved deletion of these obsolete greeting-sample files, which have now been removed:

- `src/main/java/com/example/GradleSwing/App.java`
- `src/main/java/com/example/GradleSwing/NewJFrame.java`
- `src/main/java/com/example/GradleSwing/NewJFrame.form`
- `src/test/java/com/example/GradleSwing/AppTest.java`

The README now describes the current Campus Bites sources. The original development results in other checklists remain historical records. The Gradle wrapper, migration history, private backups, and application data are retained.

Post-removal verification: the same test/build/installDist command succeeded in 37 seconds. **47 tests passed, zero failures/errors/skips** (the removed greeting test accounts for the reduction from 48). All four approved files are absent, no legacy sample references remain under `src`, and the rebuilt application JAR contains `com/campusbites/Main.class` with zero `com/example` entries. Distributions were rebuilt. No commit or push was performed.
