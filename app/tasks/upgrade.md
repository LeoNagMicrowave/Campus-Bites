# Approved Campus Bites upgrade

Incremental update approved by the user. Preserve the existing Swing/Gradle/JDBC application and data.

- [x] Back up the current database/images and verify the backup before migration.
- [x] Add and rehearse schema version 2, grandfathering owners of any existing listing once.
- [x] Enforce authenticated actor, role, suspension, seller approval, and effective product availability in services.
- [x] Add controlled one-time administrator setup, settings, dashboard, management, monitoring, and logs.
- [x] Add seller applications, review, rejection reasons, and reapplication.
- [x] Refine every existing screen using shared styling and accessible desktop layouts.
- [x] Run migration/security/marketplace regression tests and desktop tests at supported sizes.
- [x] Build the distribution and update setup, backup/recovery, and demonstration instructions.

## Approved policy details

- Administrator setup uses an explicit `--setup-admin` launch, never public registration or hardcoded credentials.
- Pending applications may be reviewed while their applicant is suspended. Approval never reactivates an account.
- Active participants may message existing suspended counterparts; suspended actors cannot read or send until reactivated.
- Existing orders and reservations survive hiding and suspension. Active sellers may fulfill orders for hidden products.
- Seller approval is permanent for this upgrade; no separate seller-revocation workflow.
- No automatic deletion, commit, push, or destructive recovery operations.

## Verification and review

Implemented incrementally in the existing architecture. Original entry point, Gradle structure, v1 schema creation, marketplace services/DAOs, existing order states, centavo totals, managed images, and transaction reservations are retained. New administration/application modules share private session authorization and the original JDBC transaction approach.

Verification: 43 automated tests passed with zero failures/errors/skips. Includes 15 original marketplace regressions, 16 administrative/business/privacy cases, 4 legacy migration/backup/failure cases, 2 session-generation tests, 2 desktop flows, 3 configuration tests, and the original sample test. Desktop tests exercise real buyer/seller/admin controls, setup, application/approval, moderation, stale suspended sessions, restriction/reactivation, messaging, profile, password change, and account switching. Screenshots cover all screens at 1024x650 plus 1280x800 and 1600x900 shell checks. Reviewed generated images for layout, scroll access, input affordances, and navigation; fixed observed issues.

Data safety: `backups/pre-admin-20261127-190501` is a consistent snapshot of the actual default database, with an integrity result of ok, one user, and zero marketplace rows. A copy in `build/upgrade-rehearsal-v2` migrated and reopened successfully. Every original field was compared with the snapshot and matched; foreign-key checks passed. Main startup using installed distribution libraries displayed login and seeded no administrator. The live database was verified to remain at version 1; its next normal launch creates the automatic verified backup before migration. No administrator credentials have been chosen for the user.

Build command: `..\gradlew.bat :app:test :app:build :app:installDist --console=plain --no-daemon`. Final run passed in 32 seconds after all source changes: 43 tests, zero failures/errors/skips. ZIP/TAR and installed launcher generated. Final marketplace screenshot confirms stock/category text remains visible. Gradle required its normal network/cache access under the environment's automatic approval review; approval succeeded.

Limitations: original PDF is unavailable, so visual fidelity to it is unverified. SansSerif fallback is retained; no fonts or dependencies were added. Native NetBeans menu operation and display scaling beyond the current desktop environment were not independently tested. Gradle compile/run/distribution paths and supported logical window sizes were exercised. The local database and app files remain under the operating-system user's control; this is not a tamper-proof networked security system. No automatic credential recovery, extra administrator creation, seller revocation, or administrator order override is added.
