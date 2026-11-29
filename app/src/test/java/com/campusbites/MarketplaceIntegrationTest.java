package com.campusbites;

import com.campusbites.database.Database;
import com.campusbites.model.*;
import com.campusbites.service.MarketplaceService;
import com.campusbites.util.Passwords;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Real SQLite tests, isolated from students' application data. */
class MarketplaceIntegrationTest {
    @TempDir Path directory;
    private MarketplaceFixture service;
    private User seller;
    private User buyer;

    @BeforeEach void createAccounts() {
        service = new MarketplaceFixture(directory, "campus.test");
        seller = service.register("Sam Seller", "12-14-2525", "sam@campus.test", password());
        buyer = service.register("Bea Buyer", "12-14-2526", "bea@campus.test", password());
        service.approve(seller.id());
    }

    @Test void authenticationRejectsInvalidCredentialsAndDuplicateIdentities() {
        assertEquals(seller.id(), service.login("12-14-2525", password()).id());
        assertEquals(buyer.id(), service.login("bea@campus.test", password()).id());
        assertThrows(RuntimeException.class, () -> service.login("12-14-2525", "incorrect".toCharArray()));
        assertThrows(RuntimeException.class, () -> service.login("missing", password()));
        assertThrows(RuntimeException.class, () -> service.register("Duplicate", "12-14-2525", "other@campus.test", password()));
        assertThrows(RuntimeException.class, () -> service.register("Duplicate", "12-14-2527", "SAM@CAMPUS.TEST", password()));
        assertThrows(RuntimeException.class, () -> service.register("", "12-14-2527", "other@campus.test", password()));
        assertThrows(RuntimeException.class, () -> service.register("Student", "12-14-2527", "not-an-email", password()));
        assertThrows(RuntimeException.class, () -> service.register("Student", "12-14-2527", "student@elsewhere.test", password()));
        assertThrows(RuntimeException.class, () -> service.register("Student", "12-14-2527", "student@campus.test.evil", password()));
        assertThrows(RuntimeException.class, () -> service.register("Student", "12-14-2527", "student@campus.test", "short".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> service.register("Student", "name@school.test", "student@campus.test", password()));
    }

    @Test void registrationRequiresTwoTwoFourDigitStudentId() {
        for (String id : new String[]{"AB-CD-EFGH", "12-1A-2525", "12142525", "1-14-2525",
                "12-1-2525", "12-14-252", "12-14-25255", "12/14/2525", "12--14-2525",
                "12-14-2525x", "１２-１４-２５２５", "12-14-25 5"}) {
            var error = assertThrows(IllegalArgumentException.class,
                    () -> service.register("Student", id, "new@campus.test", password()), id);
            assertTrue(error.getMessage().contains("00-00-0000"), id);
        }
        User student = service.register("Student", "00-99-0000", "new@campus.test", password());
        assertEquals("00-99-0000", student.studentId());
    }

    @Test void unconfiguredSchoolDomainPreventsRegistration() {
        var unconfigured = new MarketplaceService(directory.resolve("unconfigured"), "");
        assertThrows(RuntimeException.class, () -> unconfigured.register("Student", "12-14-2527", "student@campus.test", password()));
    }

    @Test void passwordHashesHaveUniqueSaltsAndAccountsSurviveRestart() throws Exception {
        try (Connection connection = new Database(directory).connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT password_hash FROM users ORDER BY id")) {
            assertTrue(result.next());
            String first = result.getString(1);
            assertTrue(result.next());
            String second = result.getString(1);
            assertNotEquals(new String(password()), first);
            assertNotEquals(first, second, "Identical passwords must use independent salts");
            assertTrue(Passwords.verify(password(), first));
            assertFalse(Passwords.verify("wrong-password".toCharArray(), first));
        }
        MarketplaceFixture reopened = new MarketplaceFixture(directory, "campus.test");
        assertEquals(seller, reopened.login("12-14-2525", password()));
        try (Connection connection = new Database(directory).connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            assertTrue(result.next());
            assertEquals(1, result.getInt(1));
        }
    }

    @Test void listingCrudSearchAndCategoryFiltersUsePersistedData() {
        Product meal = listing("Adobo Rice Bowl", 6500, 5, "Meals");
        Product snack = listing("Turon", 2500, 3, "Snacks");
        listing("Sold Out", 1000, 0, "Desserts");
        assertEquals(List.of(meal.id()), service.browse("adobo", "All").stream().map(Product::id).toList());
        assertEquals(2, service.browse("Sam Seller", "All").size());
        assertEquals(List.of(snack.id()), service.browse("", "Snacks").stream().map(Product::id).toList());
        assertTrue(service.browse("no matches", "All").isEmpty());
        assertTrue(service.browse("' OR 1=1 --", "All").isEmpty());
        Product edited = service.saveProduct(seller.id(), draft("Chicken Bowl", 7550, 7, "Meals"), meal.id(), meal.stock());
        assertEquals("Chicken Bowl", edited.name());
        assertEquals(7550, edited.priceCentavos());
        assertEquals(7, edited.stock());
        assertThrows(RuntimeException.class, () -> service.saveProduct(buyer.id(), draft("Stolen", 1000, 1, "Meals"), meal.id()));
        assertThrows(RuntimeException.class, () -> service.removeProduct(buyer.id(), meal.id()));
        service.removeProduct(seller.id(), snack.id());
        assertTrue(service.browse("Turon", "All").isEmpty());
        assertFalse(service.product(snack.id()).active());
        assertEquals(edited, new MarketplaceFixture(directory, "campus.test").product(meal.id()));
    }

    @Test void invalidListingsCannotBeSaved() {
        assertThrows(RuntimeException.class, () -> service.saveProduct(seller.id(), draft("", 1000, 1, "Meals"), null));
        assertThrows(RuntimeException.class, () -> service.saveProduct(seller.id(), draft("Meal", 0, 1, "Meals"), null));
        assertThrows(RuntimeException.class, () -> service.saveProduct(seller.id(), draft("Meal", -1, 1, "Meals"), null));
        assertThrows(RuntimeException.class, () -> service.saveProduct(seller.id(), draft("Meal", 1000, -1, "Meals"), null));
        assertThrows(RuntimeException.class, () -> service.saveProduct(seller.id(), draft("Meal", 1000, 1, "Unknown"), null));
        assertThrows(IllegalArgumentException.class, () -> service.saveProduct(seller.id(), draft("Meal", 1000, 1, null), null));
        assertThrows(RuntimeException.class, () -> service.saveProduct(seller.id(),
                new ProductDraft("Meal", "Description", 1000, 1, "Meals", "", List.of()), null));
        assertThrows(RuntimeException.class, () -> service.saveProduct(seller.id(),
                new ProductDraft("Meal", "Description", 1000, 1, "Meals", "", List.of("Off-campus")), null));
        assertThrows(IllegalArgumentException.class, () -> service.saveProduct(seller.id(),
                new ProductDraft("Meal", "Description", 1000, 1, "Meals", "", java.util.Arrays.asList("Main Lobby", null)), null));
        assertTrue(service.productsBySeller(seller.id()).isEmpty());
    }

    @Test void staleListingEditsCannotRestoreStockReservedByAnOrder() {
        Product openedInEditor = listing("Adobo", 6500, 5, "Meals");
        Order order = service.placeOrder(buyer.id(), openedInEditor.id(), 2, "Main Lobby");
        ProductDraft staleDraft = draft("Updated Adobo", 6500, openedInEditor.stock(), "Meals");

        IllegalArgumentException stale = assertThrows(IllegalArgumentException.class,
                () -> service.saveProduct(seller.id(), staleDraft, openedInEditor.id(), openedInEditor.stock()));
        assertTrue(stale.getMessage().contains("Reopen"));
        assertEquals(3, service.product(openedInEditor.id()).stock());
        assertEquals("Adobo", service.product(openedInEditor.id()).name());
        assertThrows(IllegalArgumentException.class,
                () -> service.saveProduct(seller.id(), staleDraft, openedInEditor.id()));

        Product refreshed = service.product(openedInEditor.id());
        Product saved = service.saveProduct(seller.id(), draft("Updated Adobo", 6500, refreshed.stock(), "Meals"),
                refreshed.id(), refreshed.stock());
        assertEquals("Updated Adobo", saved.name());
        assertEquals(3, saved.stock());
        service.transition(buyer.id(), order.id(), OrderStatus.CANCELLED, null);
        assertEquals(5, service.product(openedInEditor.id()).stock());
    }

    @Test void ordersReserveExactStockAndMoneyAndRejectInvalidRequests() {
        Product product = listing("Adobo", 6550, 5, "Meals");
        assertThrows(RuntimeException.class, () -> service.placeOrder(seller.id(), product.id(), 1, "Main Lobby"));
        assertThrows(RuntimeException.class, () -> service.placeOrder(buyer.id(), product.id(), 0, "Main Lobby"));
        assertThrows(RuntimeException.class, () -> service.placeOrder(buyer.id(), product.id(), -1, "Main Lobby"));
        assertThrows(RuntimeException.class, () -> service.placeOrder(buyer.id(), product.id(), 6, "Main Lobby"));
        assertThrows(RuntimeException.class, () -> service.placeOrder(buyer.id(), product.id(), 1, "Library Entrance"));
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(buyer.id(), product.id(), 1, null));
        assertEquals(5, service.product(product.id()).stock());
        assertTrue(service.buyerOrders(buyer.id()).isEmpty());
        Order order = service.placeOrder(buyer.id(), product.id(), 2, "Main Lobby");
        assertEquals(OrderStatus.PENDING, order.status());
        assertEquals(6550, order.unitPriceCentavos());
        assertEquals(13100, order.totalPriceCentavos());
        assertEquals(3, service.product(product.id()).stock());
        assertEquals(1, service.buyerOrders(buyer.id()).size());
        assertEquals(order.id(), service.sellerOrders(seller.id()).get(0).id());
    }

    @Test void soldOutAndRemovedProductsCannotBeOrdered() {
        Product soldOut = listing("No Stock", 1000, 0, "Snacks");
        Product removed = listing("Removed", 1000, 2, "Snacks");
        service.removeProduct(seller.id(), removed.id());
        assertThrows(RuntimeException.class, () -> service.placeOrder(buyer.id(), soldOut.id(), 1, "Main Lobby"));
        assertThrows(RuntimeException.class, () -> service.placeOrder(buyer.id(), removed.id(), 1, "Main Lobby"));
    }

    @Test void concurrentOrdersCannotOversellTheLastItem() throws Exception {
        Product product = listing("Last Cookie", 4000, 1, "Desserts");
        var pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            var attempt = (java.util.concurrent.Callable<Boolean>) () -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                try {
                    service.placeOrder(buyer.id(), product.id(), 1, "Main Lobby");
                    return true;
                } catch (RuntimeException expected) {
                    return false;
                }
            };
            var first = pool.submit(attempt);
            var second = pool.submit(attempt);
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            int successes = (first.get(20, TimeUnit.SECONDS) ? 1 : 0) + (second.get(20, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successes);
            assertEquals(0, service.product(product.id()).stock());
            assertEquals(1, service.buyerOrders(buyer.id()).size());
        } finally {
            start.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    @Test void pendingCancellationRestoresStockExactlyOnce() {
        Product product = listing("Adobo", 6500, 5, "Meals");
        Order order = service.placeOrder(buyer.id(), product.id(), 2, "Main Lobby");
        assertThrows(RuntimeException.class, () -> service.transition(seller.id(), order.id(), OrderStatus.CANCELLED, null));
        service.transition(buyer.id(), order.id(), OrderStatus.CANCELLED, null);
        assertEquals(5, service.product(product.id()).stock());
        assertEquals(OrderStatus.CANCELLED, onlyBuyerOrder().status());
        assertThrows(RuntimeException.class, () -> service.transition(buyer.id(), order.id(), OrderStatus.CANCELLED, null));
        assertThrows(RuntimeException.class, () -> service.transition(seller.id(), order.id(), OrderStatus.ACCEPTED, null));
        assertEquals(5, service.product(product.id()).stock());
    }

    @Test void rejectionRestoresStockAndCannotAdvance() {
        Product product = listing("Turon", 2500, 4, "Snacks");
        Order order = service.placeOrder(buyer.id(), product.id(), 3, "Main Lobby");
        assertThrows(RuntimeException.class, () -> service.transition(buyer.id(), order.id(), OrderStatus.REJECTED, null));
        service.transition(seller.id(), order.id(), OrderStatus.REJECTED, null);
        assertEquals(OrderStatus.REJECTED, onlyBuyerOrder().status());
        assertEquals(4, service.product(product.id()).stock());
        assertThrows(RuntimeException.class, () -> service.transition(seller.id(), order.id(), OrderStatus.REJECTED, null));
        assertThrows(RuntimeException.class, () -> service.transition(seller.id(), order.id(), OrderStatus.ACCEPTED, null));
        assertEquals(4, service.product(product.id()).stock());
    }

    @Test void sellerWorkflowEnforcesAuthorizationAndSequenceWithoutDoubleDeduction() {
        Product product = listing("Meal", 6500, 5, "Meals");
        Order order = service.placeOrder(buyer.id(), product.id(), 2, "Main Lobby");
        assertThrows(RuntimeException.class, () -> service.transition(buyer.id(), order.id(), OrderStatus.ACCEPTED, "12:30"));
        assertThrows(RuntimeException.class, () -> service.transition(seller.id(), order.id(), OrderStatus.COMPLETED, null));
        service.transition(seller.id(), order.id(), OrderStatus.ACCEPTED, "12:30");
        assertEquals("12:30", onlyBuyerOrder().pickupTime());
        assertEquals(3, service.product(product.id()).stock());
        assertThrows(RuntimeException.class, () -> service.transition(buyer.id(), order.id(), OrderStatus.CANCELLED, null));
        service.transition(seller.id(), order.id(), OrderStatus.PREPARING, null);
        service.transition(seller.id(), order.id(), OrderStatus.READY_FOR_PICKUP, null);
        service.transition(seller.id(), order.id(), OrderStatus.COMPLETED, null);
        assertEquals(OrderStatus.COMPLETED, onlyBuyerOrder().status());
        assertEquals(3, service.product(product.id()).stock());
        assertThrows(RuntimeException.class, () -> service.transition(seller.id(), order.id(), OrderStatus.REJECTED, null));
    }

    @Test void historicalSnapshotsSurviveEditsRemovalAndDatabaseRestart() {
        Product product = listing("Original Meal", 6500, 5, "Meals");
        Order order = service.placeOrder(buyer.id(), product.id(), 2, "Main Lobby");
        service.saveProduct(seller.id(), draft("New Meal", 9900, 3, "Meals"), product.id(), service.product(product.id()).stock());
        service.removeProduct(seller.id(), product.id());
        MarketplaceFixture reopened = new MarketplaceFixture(directory, "campus.test");
        Order historical = reopened.buyerOrders(buyer.id()).get(0);
        assertEquals(order.id(), historical.id());
        assertEquals("Original Meal", historical.productName());
        assertEquals(6500, historical.unitPriceCentavos());
        assertEquals(13000, historical.totalPriceCentavos());
        assertEquals(order.id(), reopened.sellerOrders(seller.id()).get(0).id());
        reopened.transition(buyer.id(), order.id(), OrderStatus.CANCELLED, null);
        assertEquals(5, reopened.product(product.id()).stock());
        assertFalse(reopened.product(product.id()).active());
    }

    @Test void messagesSupportRepliesContactsPersistenceAndParticipantPrivacy() {
        Product product = listing("Cookies", 4000, 5, "Desserts");
        service.sendMessage(buyer.id(), seller.id(), product.id(), "Are these available?");
        service.sendMessage(seller.id(), buyer.id(), product.id(), "Yes, see you at the lobby!");
        var messages = service.messages(buyer.id(), seller.id());
        assertEquals(2, messages.size());
        assertEquals(buyer.id(), messages.get(0).senderId());
        assertEquals("Are these available?", messages.get(0).text());
        assertNotNull(messages.get(0).sentAt());
        assertEquals(messages, service.messages(seller.id(), buyer.id()));
        assertEquals(seller.id(), service.contacts(buyer.id()).get(0).id());
        assertEquals(buyer.id(), service.contacts(seller.id()).get(0).id());
        User outsider = service.register("Other Student", "12-14-2527", "other@campus.test", password());
        assertTrue(service.messages(outsider.id(), seller.id()).isEmpty());
        assertTrue(service.contacts(outsider.id()).isEmpty());
        assertThrows(RuntimeException.class, () -> service.sendMessage(buyer.id(), seller.id(), product.id(), "   "));
        assertThrows(RuntimeException.class, () -> service.sendMessage(buyer.id(), buyer.id(), product.id(), "Self message"));
        assertEquals(2, new MarketplaceFixture(directory, "campus.test").messages(buyer.id(), seller.id()).size());
    }

    @Test void profileCountsAndDisplayNameChangesPersistWithoutChangingIdentity() {
        Product product = listing("Adobo", 6500, 5, "Meals");
        service.placeOrder(buyer.id(), product.id(), 1, "Main Lobby");
        assertEquals(new ProfileCounts(1, 0, 1), service.profileCounts(seller.id()));
        assertEquals(new ProfileCounts(0, 1, 0), service.profileCounts(buyer.id()));
        User updated = service.updateName(buyer.id(), "Bea New Name");
        assertEquals("Bea New Name", updated.fullName());
        assertEquals(buyer.studentId(), updated.studentId());
        assertEquals(buyer.email(), updated.email());
        assertThrows(RuntimeException.class, () -> service.updateName(buyer.id(), "   "));
        assertEquals(updated, new MarketplaceService(directory, "campus.test").login("12-14-2526", password()));
    }

    @Test void imageImportCopiesValidPhotosAndRejectsInvalidFiles() throws Exception {
        Path source = directory.resolve("source.png");
        BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        assertTrue(ImageIO.write(image, "png", source.toFile()));
        Path imported = Path.of(service.importImage(source));
        assertNotEquals(source, imported);
        assertTrue(imported.startsWith(directory.resolve("images")));
        assertArrayEquals(Files.readAllBytes(source), Files.readAllBytes(imported));
        assertNotNull(ImageIO.read(imported.toFile()));
        Path invalid = directory.resolve("invalid.png");
        Files.writeString(invalid, "This is not an image");
        assertThrows(RuntimeException.class, () -> service.importImage(invalid));
        assertThrows(RuntimeException.class, () -> service.importImage(directory.resolve("missing.png")));
        assertThrows(RuntimeException.class, () -> service.importImage(directory.resolve("document.txt")));
    }

    private Order onlyBuyerOrder() { return service.buyerOrders(buyer.id()).get(0); }
    private Product listing(String name, long price, int stock, String category) {
        return service.saveProduct(seller.id(), draft(name, price, stock, category), null);
    }
    private ProductDraft draft(String name, long price, int stock, String category) {
        return new ProductDraft(name, "Fresh homemade campus food", price, stock, category, "", List.of("Main Lobby", "Canteen Area"));
    }
    private char[] password() { return "CampusBites!123".toCharArray(); }
}
