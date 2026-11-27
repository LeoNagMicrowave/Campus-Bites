package com.campusbites;

import com.campusbites.database.Database;
import com.campusbites.model.*;
import com.campusbites.service.MarketplaceService;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Separate real, authenticated connections represent different desktop clients in regression tests. */
final class MarketplaceFixture {
    static final String DOMAIN = "campus.test";
    static char[] password() { return "CampusBites!123".toCharArray(); }
    private final Path directory;
    private final String domains;
    private final MarketplaceService registration;
    private final Map<Long, MarketplaceService> sessions = new ConcurrentHashMap<>();

    MarketplaceFixture(Path directory, String domains) {
        this.directory = directory; this.domains = domains;
        registration = new MarketplaceService(directory, domains);
        if (!registration.hasAdmin()) registration.setupAdmin("Campus Administrator", "ADMIN", "admin@campus.test", password());
    }

    MarketplaceService client(long actor) {
        return sessions.computeIfAbsent(actor, id -> {
            try (var connection = new Database(directory).connect();
                 var statement = connection.prepareStatement("SELECT student_id FROM users WHERE id=?")) {
                statement.setLong(1, id);
                try (var result = statement.executeQuery()) {
                    if (!result.next()) throw new AssertionError("Unknown test account: " + id);
                    MarketplaceService client = new MarketplaceService(directory, domains);
                    client.login(result.getString(1), password());
                    return client;
                }
            } catch (SQLException ex) { throw new AssertionError(ex); }
        });
    }

    MarketplaceService administrator() {
        MarketplaceService admin = new MarketplaceService(directory, domains);
        admin.login("ADMIN", password()); return admin;
    }

    void approve(long seller) {
        MarketplaceService applicant = client(seller);
        var application = applicant.submitApplication(seller, new ApplicationDraft("Student Kitchen", "Homemade campus food", List.of("Meals", "Snacks", "Drinks", "Desserts"), true));
        MarketplaceService admin = administrator();
        admin.reviewApplication(admin.currentUser().id(), application.id(), true, "Approved for campus selling");
    }

    private MarketplaceService student() {
        try (var connection = new Database(directory).connect();
             var statement = connection.prepareStatement("SELECT id FROM users WHERE role='STUDENT' ORDER BY id LIMIT 1");
             var result = statement.executeQuery()) {
            if (!result.next()) throw new AssertionError("No test student");
            return client(result.getLong(1));
        } catch (SQLException ex) { throw new AssertionError(ex); }
    }

    User register(String name, String id, String email, char[] password) { return registration.register(name, id, email, password); }
    User login(String id, char[] password) { return registration.login(id, password); }
    List<Product> browse(String search, String category) { return student().browse(search, category); }
    Product product(long id) { return student().product(id); }
    List<Product> productsBySeller(long actor) { return client(actor).productsBySeller(actor); }
    Product saveProduct(long actor, ProductDraft draft, Long id) { return client(actor).saveProduct(actor, draft, id); }
    Product saveProduct(long actor, ProductDraft draft, Long id, Integer expectedStock) { return client(actor).saveProduct(actor, draft, id, expectedStock); }
    void removeProduct(long actor, long id) { client(actor).removeProduct(actor, id); }
    Order placeOrder(long actor, long product, int quantity, String location) { return client(actor).placeOrder(actor, product, quantity, location); }
    List<Order> buyerOrders(long actor) { return client(actor).buyerOrders(actor); }
    List<Order> sellerOrders(long actor) { return client(actor).sellerOrders(actor); }
    void transition(long actor, long order, OrderStatus next, String pickup) { client(actor).transition(actor, order, next, pickup); }
    List<Message> messages(long actor, long other) { return client(actor).messages(actor, other); }
    void sendMessage(long actor, long other, Long product, String text) { client(actor).sendMessage(actor, other, product, text); }
    List<User> contacts(long actor) { return client(actor).contacts(actor); }
    ProfileCounts profileCounts(long actor) { return client(actor).profileCounts(actor); }
    User updateName(long actor, String name) { return client(actor).updateName(actor, name); }
    String importImage(Path source) { return student().importImage(source); }
}
