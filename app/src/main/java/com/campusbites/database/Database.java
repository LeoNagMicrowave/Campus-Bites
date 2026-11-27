package com.campusbites.database;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.LinkOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.io.IOException;
import java.time.Instant;
import java.util.Properties;
import java.util.UUID;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Opens short-lived connections. Each connection enables foreign keys and a busy timeout. */
public final class Database {
    private final Path directory;

    public Database(Path directory) {
        this.directory = directory.toAbsolutePath();
        try {
            Files.createDirectories(this.directory);
            Class.forName("org.sqlite.JDBC");
            initialize();
        } catch (IOException | ClassNotFoundException | SQLException e) {
            throw new IllegalStateException("Could not open Campus Bites data folder.", e);
        }
    }

    public Path directory() {
        return directory;
    }

    public Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + directory.resolve("campusbites.db"));
        try {
            try (Statement s = c.createStatement()) {
                s.execute("PRAGMA foreign_keys=ON");
                s.execute("PRAGMA busy_timeout=10000");
            }
            return c;
        } catch (SQLException | RuntimeException failure) {
            try {
                c.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    private void initialize() throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            int version;
            try (ResultSet r = s.executeQuery("PRAGMA user_version")) {
                r.next();
                version = r.getInt(1);
            }
            if (version > 2) {
                throw new SQLException("Database was created by a newer application.");
            }
            if (version == 2) {
                return;
            }
            if (version == 1) {
                migrateToVersionTwo(c, true);
                return;
            }
            c.setAutoCommit(false);
            try {
                s.executeUpdate("""
                        CREATE TABLE users(
                            id INTEGER PRIMARY KEY,
                            student_id TEXT NOT NULL UNIQUE COLLATE NOCASE,
                            full_name TEXT NOT NULL,
                            email TEXT NOT NULL UNIQUE COLLATE NOCASE,
                            password_hash TEXT NOT NULL,
                            created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                        )
                        """);
                s.executeUpdate("""
                        CREATE TABLE products(
                            id INTEGER PRIMARY KEY,
                            seller_id INTEGER NOT NULL REFERENCES users(id),
                            name TEXT NOT NULL,
                            description TEXT NOT NULL,
                            price_centavos INTEGER NOT NULL CHECK(price_centavos>0),
                            stock INTEGER NOT NULL CHECK(stock>=0),
                            category TEXT NOT NULL,
                            image_path TEXT NOT NULL DEFAULT '',
                            is_active INTEGER NOT NULL DEFAULT 1,
                            created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                        )
                        """);
                s.executeUpdate("""
                        CREATE TABLE product_pickup_locations(
                            id INTEGER PRIMARY KEY,
                            product_id INTEGER NOT NULL REFERENCES products(id),
                            location_name TEXT NOT NULL,
                            UNIQUE(product_id,location_name)
                        )
                        """);
                s.executeUpdate("""
                        CREATE TABLE orders(
                            id INTEGER PRIMARY KEY,
                            buyer_id INTEGER NOT NULL REFERENCES users(id),
                            seller_id INTEGER NOT NULL REFERENCES users(id),
                            product_id INTEGER NOT NULL REFERENCES products(id),
                            product_name TEXT NOT NULL,
                            image_path TEXT NOT NULL DEFAULT '',
                            quantity INTEGER NOT NULL CHECK(quantity>0),
                            unit_price_centavos INTEGER NOT NULL,
                            total_price_centavos INTEGER NOT NULL,
                            pickup_location TEXT NOT NULL,
                            pickup_time TEXT,
                            status TEXT NOT NULL,
                            created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                        )
                        """);
                s.executeUpdate("""
                        CREATE TABLE messages(
                            id INTEGER PRIMARY KEY,
                            sender_id INTEGER NOT NULL REFERENCES users(id),
                            receiver_id INTEGER NOT NULL REFERENCES users(id),
                            product_id INTEGER REFERENCES products(id),
                            message_text TEXT NOT NULL,
                            sent_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                        )
                        """);
                s.executeUpdate("CREATE INDEX orders_buyer ON orders(buyer_id,created_at)");
                s.executeUpdate("CREATE INDEX orders_seller ON orders(seller_id,created_at)");
                s.executeUpdate("CREATE INDEX messages_people ON messages(sender_id,receiver_id,id)");
                s.execute("PRAGMA user_version=1");
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
            c.setAutoCommit(true);
            migrateToVersionTwo(c, false);
        }
    }

    /** Additive migration keeps every identity, password, listing, message and stock reservation intact. */
    private void migrateToVersionTwo(Connection c, boolean needsBackup) throws SQLException {
        if (needsBackup) {
            backupVersionOne(c);
        }
        try (Statement s = c.createStatement()) {
            s.execute("BEGIN IMMEDIATE");
            try {
                // A second application may have completed the same upgrade while this one waited.
                boolean alreadyUpgraded;
                try (ResultSet version = s.executeQuery("PRAGMA user_version")) {
                    version.next();
                    alreadyUpgraded = version.getInt(1) == 2;
                }
                if (alreadyUpgraded) {
                    s.execute("COMMIT");
                    return;
                }
                s.executeUpdate("ALTER TABLE users ADD COLUMN role TEXT NOT NULL DEFAULT 'STUDENT' CHECK(role IN ('STUDENT','ADMIN'))");
                s.executeUpdate("ALTER TABLE users ADD COLUMN account_status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK(account_status IN ('ACTIVE','SUSPENDED'))");
                s.executeUpdate("ALTER TABLE users ADD COLUMN suspension_reason TEXT NOT NULL DEFAULT ''");
                s.executeUpdate("ALTER TABLE users ADD COLUMN suspended_at TEXT");
                s.executeUpdate("ALTER TABLE users ADD COLUMN suspended_by INTEGER REFERENCES users(id)");
                s.executeUpdate("ALTER TABLE products ADD COLUMN is_hidden INTEGER NOT NULL DEFAULT 0 CHECK(is_hidden IN (0,1))");
                s.executeUpdate("ALTER TABLE products ADD COLUMN moderation_reason TEXT NOT NULL DEFAULT ''");
                s.executeUpdate("ALTER TABLE products ADD COLUMN moderated_at TEXT");
                s.executeUpdate("ALTER TABLE products ADD COLUMN moderated_by INTEGER REFERENCES users(id)");
                s.executeUpdate("CREATE UNIQUE INDEX one_administrator ON users(role) WHERE role='ADMIN'");
                s.executeUpdate("""
                        CREATE TRIGGER administrator_must_be_active_insert BEFORE INSERT ON users
                        WHEN NEW.role='ADMIN' AND NEW.account_status<>'ACTIVE'
                        BEGIN SELECT RAISE(ABORT,'Administrator accounts cannot be suspended'); END
                        """);
                s.executeUpdate("""
                        CREATE TRIGGER administrator_must_be_active_update BEFORE UPDATE OF role,account_status ON users
                        WHEN NEW.role='ADMIN' AND NEW.account_status<>'ACTIVE'
                        BEGIN SELECT RAISE(ABORT,'Administrator accounts cannot be suspended'); END
                        """);
                createReasonTriggers(s, "users", "suspension_reason", "NEW.account_status='SUSPENDED'");
                createReasonTriggers(s, "products", "moderation_reason", "NEW.is_hidden=1");
                s.executeUpdate("""
                        CREATE TABLE seller_applications(
                            id INTEGER PRIMARY KEY,
                            user_id INTEGER NOT NULL REFERENCES users(id),
                            shop_name TEXT NOT NULL CHECK(length(shop_name)<=80 AND length(trim(shop_name,char(9)||char(10)||char(13)||' '))>0),
                            reason TEXT NOT NULL CHECK(length(reason)<=2000 AND length(trim(reason,char(9)||char(10)||char(13)||' '))>0),
                            rules_agreed INTEGER NOT NULL CHECK(rules_agreed=1),
                            status TEXT NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','APPROVED','REJECTED')),
                            rejection_reason TEXT NOT NULL DEFAULT '' CHECK(length(rejection_reason)<=2000
                                AND (status<>'REJECTED' OR length(trim(rejection_reason,char(9)||char(10)||char(13)||' '))>0)),
                            submitted_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            reviewed_at TEXT,
                            reviewed_by INTEGER REFERENCES users(id)
                        )
                        """);
                s.executeUpdate("CREATE UNIQUE INDEX one_pending_seller_application ON seller_applications(user_id) WHERE status='PENDING'");
                s.executeUpdate("CREATE INDEX seller_applications_status_date ON seller_applications(status,submitted_at,id)");
                s.executeUpdate("CREATE INDEX seller_applications_user_date ON seller_applications(user_id,submitted_at,id)");
                s.executeUpdate("""
                        CREATE TABLE seller_application_categories(
                            application_id INTEGER NOT NULL REFERENCES seller_applications(id),
                            category TEXT NOT NULL CHECK(category IN ('Meals','Snacks','Drinks','Desserts')),
                            PRIMARY KEY(application_id,category)
                        )
                        """);
                s.executeUpdate("""
                        CREATE TABLE seller_profiles(
                            user_id INTEGER PRIMARY KEY REFERENCES users(id),
                            shop_name TEXT NOT NULL CHECK(length(shop_name)<=80
                                AND (source='LEGACY' OR length(trim(shop_name,char(9)||char(10)||char(13)||' '))>0)),
                            approved_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            approved_by INTEGER REFERENCES users(id),
                            application_id INTEGER UNIQUE REFERENCES seller_applications(id),
                            source TEXT NOT NULL CHECK(source IN ('LEGACY','APPLICATION'))
                        )
                        """);
                // Owners of removed and zero-stock listings are existing sellers too. No historical shop name is invented.
                // approved_at records this migration's permission grant, not a claimed historical approval date.
                s.executeUpdate("""
                        INSERT INTO seller_profiles(user_id,shop_name,source)
                        SELECT DISTINCT u.id,'','LEGACY' FROM users u JOIN products p ON p.seller_id=u.id
                        """);
                s.executeUpdate("""
                        CREATE TABLE admin_logs(
                            id INTEGER PRIMARY KEY,
                            admin_id INTEGER NOT NULL REFERENCES users(id),
                            action TEXT NOT NULL,
                            target_type TEXT NOT NULL,
                            target_id INTEGER NOT NULL,
                            reason TEXT NOT NULL DEFAULT '' CHECK(length(reason)<=2000),
                            old_value TEXT NOT NULL DEFAULT '',
                            new_value TEXT NOT NULL DEFAULT '',
                            created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                        )
                        """);
                s.executeUpdate("CREATE INDEX admin_logs_date ON admin_logs(created_at,id)");
                s.executeUpdate("CREATE INDEX admin_logs_action_date ON admin_logs(action,created_at,id)");
                s.execute("PRAGMA user_version=2");
                s.execute("COMMIT");
            } catch (SQLException | RuntimeException e) {
                try {
                    s.execute("ROLLBACK");
                } catch (SQLException rollback) {
                    e.addSuppressed(rollback);
                }
                throw e;
            }
        }
    }

    /** Add constraints to legacy tables without rewriting their existing rows. */
    private void createReasonTriggers(Statement s, String table, String column, String requiredWhen) throws SQLException {
        String condition = "length(NEW." + column + ")>2000 OR ((" + requiredWhen
                + ") AND length(trim(NEW." + column + ",char(9)||char(10)||char(13)||' '))=0)";
        for (String operation : List.of("INSERT", "UPDATE")) {
            // All identifiers here are fixed migration constants, never caller-supplied values.
            s.executeUpdate("CREATE TRIGGER " + table + "_" + column + "_" + operation.toLowerCase(java.util.Locale.ROOT)
                    + " BEFORE " + operation + " ON " + table + " WHEN " + condition
                    + " BEGIN SELECT RAISE(ABORT,'A nonblank reason of at most 2000 characters is required'); END");
        }
    }

    /** VACUUM INTO creates a transactionally consistent SQLite copy, including committed WAL data. */
    private void backupVersionOne(Connection c) throws SQLException {
        Path folder = directory.resolve("backups").resolve("before-v2-" + UUID.randomUUID());
        try {
            Files.createDirectories(folder);
            Path snapshot = folder.resolve("campusbites.db");
            try (var statement = c.prepareStatement("VACUUM INTO ?")) {
                statement.setString(1, snapshot.toString());
                statement.execute();
            }
            Properties manifest = new Properties();
            verifySnapshot(c, snapshot, manifest);
            manifest.setProperty("database.sha256", sha256(snapshot));
            Path images = directory.resolve("images");
            if (Files.isDirectory(images, LinkOption.NOFOLLOW_LINKS)) {
                try (var paths = Files.walk(images)) {
                    for (Path source : paths.toList()) {
                        Path destination = folder.resolve("images").resolve(images.relativize(source));
                        if (Files.isSymbolicLink(source) && Files.isDirectory(source)) {
                            throw new IOException("A managed image directory is a symbolic link. Move its images into the managed folder before upgrading.");
                        }
                        if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
                            Files.createDirectories(destination);
                        } else if (Files.isRegularFile(source)) {
                            Files.copy(source, destination);
                            addImageManifest(manifest, source.toString(), folder.relativize(destination).toString(), destination);
                        } else {
                            throw new IOException("A managed image could not be copied: " + source);
                        }
                    }
                }
            } else if (Files.exists(images, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("The managed images location must be a regular directory before upgrading.");
            }
            manifest.setProperty("managedImageCount", manifest.getProperty("imageMappingCount", "0"));
            backupReferencedImages(snapshot, folder, images, manifest);
            manifest.setProperty("sourceDirectory", directory.toString());
            manifest.setProperty("schemaVersion", "1");
            manifest.setProperty("createdAt", Instant.now().toString());
            manifest.setProperty("database", "campusbites.db");
            manifest.setProperty("imageFolder", "images");
            try (var output = Files.newOutputStream(folder.resolve("manifest.properties"), StandardOpenOption.CREATE_NEW)) {
                manifest.store(output, "Campus Bites backup before schema version 2");
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("The upgrade was stopped before changing your database because its required backup could not be completed. " + e.getMessage(), e);
        } catch (SQLException e) {
            throw new IllegalArgumentException("The upgrade was stopped before changing your database because its backup could not be created or verified. Close other app instances and check the data folder, then try again.", e);
        }
    }

    private void verifySnapshot(Connection source, Path snapshot, Properties manifest) throws SQLException {
        try (Connection copy = DriverManager.getConnection("jdbc:sqlite:" + snapshot)) {
            try (Statement s = copy.createStatement(); ResultSet r = s.executeQuery("PRAGMA integrity_check")) {
                if (!r.next() || !"ok".equals(r.getString(1))) {
                    throw new SQLException("The pre-upgrade database backup failed its integrity check. Database was not migrated.");
                }
            }
            try (Statement s = copy.createStatement(); ResultSet r = s.executeQuery("PRAGMA foreign_key_check")) {
                if (r.next()) {
                    throw new SQLException("The pre-upgrade database has invalid foreign keys. Database was not migrated.");
                }
            }
            for (String table : List.of("users", "products", "product_pickup_locations", "orders", "messages")) {
                long sourceCount = tableCount(source, table);
                long backupCount = tableCount(copy, table);
                if (sourceCount != backupCount) {
                    throw new SQLException("Campus data changed during the pre-upgrade backup. Close other app instances and restart.");
                }
                manifest.setProperty("count." + table, Long.toString(backupCount));
            }
            manifest.setProperty("integrityCheck", "ok");
            manifest.setProperty("foreignKeyCheck", "ok");
        }
    }

    private long tableCount(Connection c, String table) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT count(*) FROM " + table)) {
            r.next();
            return r.getLong(1);
        }
    }

    /** External references are read and copied, never moved or modified. The manifest preserves original path mapping. */
    private void backupReferencedImages(Path snapshot, Path folder, Path images, Properties manifest) throws SQLException, IOException {
        try (Connection copy = DriverManager.getConnection("jdbc:sqlite:" + snapshot);
                Statement s = copy.createStatement(); ResultSet r = s.executeQuery("""
                        SELECT image_path FROM products WHERE trim(image_path)<>''
                        UNION SELECT image_path FROM orders WHERE trim(image_path)<>''
                        """)) {
            int external = 0;
            while (r.next()) {
                String original = r.getString(1);
                Path source;
                try {
                    source = Path.of(original);
                    if (!source.isAbsolute()) {
                        source = directory.resolve(source);
                    }
                    source = source.toAbsolutePath().normalize();
                } catch (RuntimeException e) {
                    throw new IOException("Unsupported product image path: " + original, e);
                }
                if (!Files.isRegularFile(source)) {
                    throw new IOException("A referenced product image is missing or unreadable: " + original
                            + ". Restore the image before upgrading.");
                }
                Path target;
                if (source.startsWith(images.toAbsolutePath().normalize())) {
                    target = folder.resolve("images").resolve(images.toAbsolutePath().normalize().relativize(source));
                    if (!Files.isRegularFile(target)) {
                        throw new IOException("A managed image was not included in the backup: " + original);
                    }
                } else {
                    Path externalFolder = folder.resolve("externalrefs");
                    Files.createDirectories(externalFolder);
                    target = externalFolder.resolve(++external + "-" + source.getFileName());
                    Files.copy(source, target);
                }
                addImageManifest(manifest, original, folder.relativize(target).toString(), target);
            }
            manifest.setProperty("externalReferenceCount", Integer.toString(external));
        }
    }

    private void addImageManifest(Properties manifest, String source, String destination, Path image) throws IOException {
        int index = Integer.parseInt(manifest.getProperty("imageMappingCount", "0"));
        manifest.setProperty("image." + index + ".source", source);
        manifest.setProperty("image." + index + ".backup", destination);
        manifest.setProperty("image." + index + ".sha256", sha256(image));
        manifest.setProperty("imageMappingCount", Integer.toString(index + 1));
    }

    private String sha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192];
                int length;
                while ((length = input.read(buffer)) != -1) {
                    digest.update(buffer, 0, length);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable.", e);
        }
    }
}
