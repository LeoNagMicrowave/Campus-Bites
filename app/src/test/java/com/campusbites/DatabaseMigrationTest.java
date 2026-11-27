package com.campusbites;

import com.campusbites.database.Database;
import com.campusbites.service.MarketplaceService;
import com.campusbites.util.Passwords;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Starts with the actual original schema, never a database already initialized by the new code. */
class DatabaseMigrationTest {
    @TempDir Path directory;
    private static final Map<String, String> LEGACY_COLUMNS = Map.of(
            "users", "id,student_id,full_name,email,password_hash,created_at",
            "products", "id,seller_id,name,description,price_centavos,stock,category,image_path,is_active,created_at,updated_at",
            "product_pickup_locations", "id,product_id,location_name",
            "orders", "id,buyer_id,seller_id,product_id,product_name,image_path,quantity,unit_price_centavos,total_price_centavos,pickup_location,pickup_time,status,created_at,updated_at",
            "messages", "id,sender_id,receiver_id,product_id,message_text,sent_at");

    @Test void migrationPreservesEveryLegacyFieldBacksUpAndGrandfathersAllListingOwnersOnce() throws Exception {
        createVersionOne();
        Map<String, List<List<String>>> original = snapshot(directory.resolve("campusbites.db"));
        MarketplaceService service = new MarketplaceService(directory, "campus.test");
        assertEquals(original, snapshot(directory.resolve("campusbites.db")));
        try (var connection = raw(directory.resolve("campusbites.db"))) {
            assertEquals(2, scalar(connection, "PRAGMA user_version"));
            assertEquals(3, scalar(connection, "SELECT count(*) FROM seller_profiles WHERE source='LEGACY'"));
            assertEquals(0, scalar(connection, "SELECT count(*) FROM seller_applications"));
            assertEquals(0, scalar(connection, "SELECT count(*) FROM admin_logs"));
            assertEquals(5, scalar(connection, "SELECT count(*) FROM users WHERE role='STUDENT' AND account_status='ACTIVE'"));
            assertEquals(0, scalar(connection, "SELECT count(*) FROM products WHERE is_hidden<>0"));
            try (var statement = connection.createStatement(); var rows = statement.executeQuery("PRAGMA foreign_key_check")) { assertFalse(rows.next()); }
        }
        service.login("LEGACY-SELLER", MarketplaceFixture.password());
        assertEquals("APPROVED", service.sellerStatus(1).status());
        assertEquals(3, service.product(10).stock());
        assertEquals(13000, service.sellerOrders(1).get(0).totalPriceCentavos());
        service.login("REMOVED-SELLER", MarketplaceFixture.password());
        assertEquals("APPROVED", service.sellerStatus(3).status());
        service.login("BUYER", MarketplaceFixture.password());
        assertEquals("NOT_APPLIED", service.sellerStatus(2).status());
        assertEquals(2, service.buyerOrders(2).size());
        assertEquals("Saved legacy message", service.messages(2, 1).get(0).text());
        service.login("NO-LISTINGS", MarketplaceFixture.password());
        assertEquals("NOT_APPLIED", service.sellerStatus(4).status());
        service.login("SOLD-OUT-SELLER", MarketplaceFixture.password());
        assertEquals("APPROVED", service.sellerStatus(5).status());
        assertFalse(service.hasAdmin());

        List<Path> backups;
        try (var entries = Files.list(directory.resolve("backups"))) { backups = entries.toList(); }
        assertEquals(1, backups.size());
        Path backup = backups.get(0);
        assertEquals(original, snapshot(backup.resolve("campusbites.db")));
        try (var connection = raw(backup.resolve("campusbites.db"))) { assertEquals(1, scalar(connection, "PRAGMA user_version")); }
        assertArrayEquals(Files.readAllBytes(directory.resolve("images/legacy.png")), Files.readAllBytes(backup.resolve("images/legacy.png")));
        assertTrue(Files.isRegularFile(backup.resolve("manifest.properties")));
        Properties manifest = new Properties();
        try (var input = Files.newInputStream(backup.resolve("manifest.properties"))) { manifest.load(input); }
        assertEquals("ok", manifest.getProperty("integrityCheck"));
        assertEquals("ok", manifest.getProperty("foreignKeyCheck"));
        assertEquals("5", manifest.getProperty("count.users"));
        assertEquals("2", manifest.getProperty("count.orders"));
        assertEquals(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(backup.resolve("campusbites.db")))), manifest.getProperty("database.sha256"));

        new Database(directory);
        new MarketplaceService(directory, "campus.test");
        assertEquals(original, snapshot(directory.resolve("campusbites.db")));
        try (var entries = Files.list(directory.resolve("backups"))) { assertEquals(1, entries.count()); }
        try (var connection = raw(directory.resolve("campusbites.db"))) { assertEquals(3, scalar(connection, "SELECT count(*) FROM seller_profiles")); }
    }

    @Test void migrationFailureRollsBackSchemaAndDataAndKeepsRecoverableVersionOneBackup() throws Exception {
        createVersionOne();
        Map<String, List<List<String>>> original = snapshot(directory.resolve("campusbites.db"));
        // A conflicting future table fails the migration after its ALTER TABLE statements.
        try (var connection = raw(directory.resolve("campusbites.db")); var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE seller_applications(blocker INTEGER)");
        }
        assertThrows(RuntimeException.class, () -> new Database(directory));
        assertEquals(original, snapshot(directory.resolve("campusbites.db")));
        try (var connection = raw(directory.resolve("campusbites.db"))) {
            assertEquals(1, scalar(connection, "PRAGMA user_version"));
            assertEquals(0, scalar(connection, "SELECT count(*) FROM pragma_table_info('users') WHERE name='role'"));
            assertEquals(0, scalar(connection, "SELECT count(*) FROM pragma_table_info('products') WHERE name='is_hidden'"));
            assertEquals(0, scalar(connection, "SELECT count(*) FROM sqlite_master WHERE name='seller_profiles'"));
        }
        try (var entries = Files.list(directory.resolve("backups"))) {
            List<Path> backups = entries.toList(); assertEquals(1, backups.size());
            assertEquals(original, snapshot(backups.get(0).resolve("campusbites.db")));
        }
    }

    @Test void externalReferencedImagesAreCopiedWithOriginalPathMapping() throws Exception {
        createVersionOne();
        Path externalImage = directory.resolve("outside-managed.png");
        Files.write(externalImage, new byte[]{7, 8, 9, 10});
        try (var connection = raw(directory.resolve("campusbites.db")); var statement = connection.prepareStatement("UPDATE products SET image_path=? WHERE id=20")) {
            statement.setString(1, externalImage.toString()); statement.executeUpdate();
        }
        Map<String, List<List<String>>> original = snapshot(directory.resolve("campusbites.db"));
        new Database(directory);
        assertEquals(original, snapshot(directory.resolve("campusbites.db")));
        Path backup;
        try (var entries = Files.list(directory.resolve("backups"))) { backup = entries.findFirst().orElseThrow(); }
        Properties manifest = new Properties();
        try (var input = Files.newInputStream(backup.resolve("manifest.properties"))) { manifest.load(input); }
        assertEquals("1", manifest.getProperty("externalReferenceCount"));
        boolean mapped = false;
        for (int i = 0; i < Integer.parseInt(manifest.getProperty("imageMappingCount")); i++) {
            if (externalImage.toString().equals(manifest.getProperty("image." + i + ".source"))) {
                Path copied = backup.resolve(manifest.getProperty("image." + i + ".backup"));
                assertArrayEquals(Files.readAllBytes(externalImage), Files.readAllBytes(copied));
                mapped = true;
            }
        }
        assertTrue(mapped, "External file must have an explicit restorable backup mapping");
        assertArrayEquals(new byte[]{7, 8, 9, 10}, Files.readAllBytes(externalImage));
    }

    @Test void missingReferencedImageStopsUpgradeBeforeAnySchemaChange() throws Exception {
        createVersionOne();
        try (var connection = raw(directory.resolve("campusbites.db")); var statement = connection.createStatement()) {
            statement.execute("UPDATE products SET image_path='missing-photo.png' WHERE id=10");
        }
        Map<String, List<List<String>>> original = snapshot(directory.resolve("campusbites.db"));
        assertThrows(RuntimeException.class, () -> new Database(directory));
        assertEquals(original, snapshot(directory.resolve("campusbites.db")));
        try (var connection = raw(directory.resolve("campusbites.db"))) {
            assertEquals(1, scalar(connection, "PRAGMA user_version"));
            assertEquals(0, scalar(connection, "SELECT count(*) FROM pragma_table_info('users') WHERE name='role'"));
        }
    }

    private void createVersionOne() throws Exception {
        Class.forName("org.sqlite.JDBC");
        Files.createDirectories(directory.resolve("images"));
        Files.write(directory.resolve("images/legacy.png"), new byte[]{1, 4, 9, 16});
        try (Connection connection = raw(directory.resolve("campusbites.db")); var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys=ON");
            statement.execute("CREATE TABLE users(id INTEGER PRIMARY KEY,student_id TEXT NOT NULL UNIQUE COLLATE NOCASE,full_name TEXT NOT NULL,email TEXT NOT NULL UNIQUE COLLATE NOCASE,password_hash TEXT NOT NULL,created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            statement.execute("CREATE TABLE products(id INTEGER PRIMARY KEY,seller_id INTEGER NOT NULL REFERENCES users(id),name TEXT NOT NULL,description TEXT NOT NULL,price_centavos INTEGER NOT NULL CHECK(price_centavos>0),stock INTEGER NOT NULL CHECK(stock>=0),category TEXT NOT NULL,image_path TEXT NOT NULL DEFAULT '',is_active INTEGER NOT NULL DEFAULT 1,created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            statement.execute("CREATE TABLE product_pickup_locations(id INTEGER PRIMARY KEY,product_id INTEGER NOT NULL REFERENCES products(id),location_name TEXT NOT NULL,UNIQUE(product_id,location_name))");
            statement.execute("CREATE TABLE orders(id INTEGER PRIMARY KEY,buyer_id INTEGER NOT NULL REFERENCES users(id),seller_id INTEGER NOT NULL REFERENCES users(id),product_id INTEGER NOT NULL REFERENCES products(id),product_name TEXT NOT NULL,image_path TEXT NOT NULL DEFAULT '',quantity INTEGER NOT NULL CHECK(quantity>0),unit_price_centavos INTEGER NOT NULL,total_price_centavos INTEGER NOT NULL,pickup_location TEXT NOT NULL,pickup_time TEXT,status TEXT NOT NULL,created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            statement.execute("CREATE TABLE messages(id INTEGER PRIMARY KEY,sender_id INTEGER NOT NULL REFERENCES users(id),receiver_id INTEGER NOT NULL REFERENCES users(id),product_id INTEGER REFERENCES products(id),message_text TEXT NOT NULL,sent_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            statement.execute("CREATE INDEX orders_buyer ON orders(buyer_id,created_at)");
            statement.execute("CREATE INDEX orders_seller ON orders(seller_id,created_at)");
            statement.execute("CREATE INDEX messages_people ON messages(sender_id,receiver_id,id)");
            String hash = Passwords.hash(MarketplaceFixture.password());
            String[] ids = {"LEGACY-SELLER", "BUYER", "REMOVED-SELLER", "NO-LISTINGS", "SOLD-OUT-SELLER"};
            for (int i = 0; i < ids.length; i++) {
                try (var user = connection.prepareStatement("INSERT INTO users(id,student_id,full_name,email,password_hash,created_at) VALUES(?,?,?,?,?,?)")) {
                    user.setInt(1, i + 1); user.setString(2, ids[i]); user.setString(3, "Legacy " + ids[i]);
                    user.setString(4, "legacy" + i + "@campus.test"); user.setString(5, hash); user.setString(6, "2026-11-20 10:00:00"); user.executeUpdate();
                }
            }
            statement.execute("INSERT INTO products VALUES(10,1,'Original Adobo','Legacy description',6500,3,'Meals','images/legacy.png',1,'2026-11-20 10:01:00','2026-11-20 10:02:00')");
            statement.execute("INSERT INTO products VALUES(20,3,'Removed Turon','Legacy removed description',2500,2,'Snacks','',0,'2026-11-20 10:01:00','2026-11-20 10:02:00')");
            statement.execute("INSERT INTO products VALUES(30,5,'Sold Out Cookies','Legacy zero-stock description',4000,0,'Desserts','',1,'2026-11-20 10:01:00','2026-11-20 10:02:00')");
            statement.execute("INSERT INTO product_pickup_locations VALUES(1,10,'Main Lobby'),(2,20,'Canteen Area'),(3,30,'Library Entrance')");
            statement.execute("INSERT INTO orders VALUES(11,2,1,10,'Original Adobo','images/legacy.png',2,6500,13000,'Main Lobby',NULL,'PENDING','2026-11-20 10:03:00','2026-11-20 10:03:00')");
            statement.execute("INSERT INTO orders VALUES(12,2,3,20,'Removed Turon','',1,2500,2500,'Canteen Area','2026-11-20 12:00','COMPLETED','2026-11-20 10:04:00','2026-11-20 12:00:00')");
            statement.execute("INSERT INTO messages VALUES(31,2,1,10,'Saved legacy message','2026-11-20 10:05:00')");
            statement.execute("PRAGMA user_version=1");
        }
    }

    private static Connection raw(Path database) throws Exception { return DriverManager.getConnection("jdbc:sqlite:" + database); }
    private static int scalar(Connection connection, String sql) throws Exception {
        try (var statement = connection.createStatement(); var result = statement.executeQuery(sql)) { assertTrue(result.next()); return result.getInt(1); }
    }
    private static Map<String, List<List<String>>> snapshot(Path database) throws Exception {
        Map<String, List<List<String>>> result = new LinkedHashMap<>();
        try (Connection connection = raw(database)) {
            for (var table : LEGACY_COLUMNS.entrySet()) {
                List<List<String>> rows = new ArrayList<>();
                try (var statement = connection.createStatement(); var row = statement.executeQuery("SELECT " + table.getValue() + " FROM " + table.getKey() + " ORDER BY id")) {
                    while (row.next()) {
                        List<String> values = new ArrayList<>();
                        for (int column = 1; column <= row.getMetaData().getColumnCount(); column++) values.add(row.getString(column));
                        rows.add(values);
                    }
                }
                result.put(table.getKey(), rows);
            }
        }
        return result;
    }
}
