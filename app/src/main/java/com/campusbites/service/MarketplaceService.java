package com.campusbites.service;

import com.campusbites.database.Database;
import com.campusbites.dao.MessageDAO;
import com.campusbites.dao.OrderDAO;
import com.campusbites.dao.ProductDAO;
import com.campusbites.dao.Sql;
import com.campusbites.dao.UserDAO;
import com.campusbites.model.Message;
import com.campusbites.model.Order;
import com.campusbites.model.OrderStatus;
import com.campusbites.model.Product;
import com.campusbites.model.ProductDraft;
import com.campusbites.model.ProfileCounts;
import com.campusbites.model.User;
import com.campusbites.model.ApplicationDraft;
import com.campusbites.model.AuditLog;
import com.campusbites.model.DashboardCounts;
import com.campusbites.model.SellerApplication;
import com.campusbites.model.SellerProfile;
import com.campusbites.util.Passwords;
import com.campusbites.util.AppConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;
import java.io.IOException;
import javax.imageio.ImageIO;

/** Business rules for a local campus marketplace. UI work calls these methods in SwingWorker. */
public final class MarketplaceService {
    public static final List<String> CATEGORIES = List.of("Meals", "Snacks", "Drinks", "Desserts");
    public static final List<String> PICKUP_LOCATIONS = List.of("Main Lobby", "Canteen Area", "Library Entrance");
    private final Database database;
    private final Set<String> domains;
    private final UserDAO users = new UserDAO();
    private final ProductDAO products = new ProductDAO();
    private final OrderDAO orders = new OrderDAO();
    private final MessageDAO messages = new MessageDAO();
    private final SessionContext session = new SessionContext();
    private final AccessPolicy access = new AccessPolicy(session);
    private final AdminService administration;
    private final SellerApplicationService sellerApplications;

    public MarketplaceService(Path dataDir, String allowedDomains) {
        database = new Database(dataDir);
        administration = new AdminService(database, access);
        sellerApplications = new SellerApplicationService(database, access);
        domains = new HashSet<>();
        if (allowedDomains != null) {
            for (String domain : allowedDomains.split(",")) {
                String value = domain.trim().toLowerCase(Locale.ROOT).replaceFirst("^@", "");
                if (!value.isEmpty()) {
                    domains.add(value);
                }
            }
        }
    }

    /** The folder holding this marketplace's database and pictures (read-only use by the UI). */
    public java.nio.file.Path dataDirectory() { return database.directory(); }

    public static MarketplaceService openDefault() {
        String location = System.getenv("CAMPUS_BITES_DATA_DIR");
        String allowed = AppConfig.schoolDomains();
        if (allowed.isBlank()) {
            allowed = System.getProperty("campusbites.schoolDomains", System.getenv("CAMPUS_BITES_SCHOOL_DOMAINS"));
        }
        Path dataDirectory = location == null || location.isBlank()
                ? Path.of(System.getProperty("user.home"), ".campus-bites") : Path.of(location);
        return new MarketplaceService(dataDirectory, allowed);
    }

    public boolean schoolDomainsConfigured() {
        return !domains.isEmpty();
    }

    public String allowedSchoolDomains() {
        return String.join(", ", new TreeSet<>(domains));
    }

    /** Session status is deliberately readable even after an administrator suspends the account. */
    public User currentUser() {
        Long id = session.userId();
        if (id == null) {
            return null;
        }
        return db(c -> users.find(c, id));
    }

    public void logout() {
        session.clear();
    }

    public boolean hasAdmin() {
        return administration.hasAdmin();
    }

    /** Explicit first-run provisioning creates a separate administrator without logging that account in. */
    public User setupAdmin(String fullName, String username, String email, char[] password) {
        return administration.setup(fullName, username, email, password);
    }

    public void changePassword(long actor, char[] current, char[] replacement) {
        administration.changePassword(actor, current, replacement);
    }

    public SellerProfile sellerStatus(long actor) {
        return sellerApplications.status(actor);
    }

    public List<SellerApplication> myApplications(long actor) {
        return sellerApplications.mine(actor);
    }

    public SellerApplication submitApplication(long actor, ApplicationDraft draft) {
        return sellerApplications.submit(actor, draft);
    }

    public List<SellerApplication> applications(long actor, String status) {
        return sellerApplications.list(actor, status);
    }

    public void reviewApplication(long actor, long id, boolean approve, String reason) {
        sellerApplications.review(actor, id, approve, reason);
    }

    public List<User> adminUsers(long actor, String search) {
        return administration.students(actor, search);
    }

    public Map<Long, SellerProfile> adminSellerStatuses(long actor) {
        return administration.sellerStatuses(actor);
    }

    public List<Product> adminProducts(long actor, String search) {
        return administration.products(actor, search);
    }

    public List<Order> adminOrders(long actor) {
        return administration.orders(actor);
    }

    public List<AuditLog> auditLogs(long actor) {
        return administration.logs(actor);
    }

    public DashboardCounts dashboardCounts(long actor) {
        return administration.counts(actor);
    }

    public void suspendUser(long actor, long target, String reason) {
        administration.setSuspended(actor, target, true, reason);
    }

    public void reactivateUser(long actor, long target, String reason) {
        administration.setSuspended(actor, target, false, reason);
    }

    public void hideProduct(long actor, long id, String reason) {
        administration.setHidden(actor, id, true, reason);
    }

    public void restoreProduct(long actor, long id, String reason) {
        administration.setHidden(actor, id, false, reason);
    }

    public User register(String fullName, String studentId, String email, char[] password) {
        long attempt = session.beginAuthentication();
        String name = required(fullName, "Full name", 120);
        String student = required(studentId, "Student ID", 60);
        String mail = required(email, "School email", 254).toLowerCase(Locale.ROOT);
        if (!student.matches("[0-9]{2}-[0-9]{2}-[0-9]{4}")) {
            throw invalid("Student ID must use the format 00-00-0000 (for example, 12-14-2525).");
        }
        if (!Pattern.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+", mail)) {
            throw invalid("Enter a valid school email address.");
        }
        if (domains.isEmpty()) {
            throw invalid("School email domains are not configured. Set school.domains in campusbites.properties and rerun the project.");
        }
        if (!domains.contains(mail.substring(mail.lastIndexOf('@') + 1))) {
            throw invalid("Use your approved school email domain: " + allowedSchoolDomains());
        }
        if (password == null || password.length < 8 || password.length > 128) {
            throw invalid("Use a password with 8 to 128 characters.");
        }
        String hash = Passwords.hash(password);
        User registered = db(c -> {
            String duplicateSql = "SELECT id FROM users WHERE student_id=? COLLATE NOCASE OR email=? COLLATE NOCASE";
            try (var p = Sql.prepare(c, duplicateSql, student, mail); var r = p.executeQuery()) {
                if (r.next()) {
                    throw invalid("That student ID or email is already registered.");
                }
            }
            long id = Sql.insert(c, "INSERT INTO users(student_id,full_name,email,password_hash) VALUES(?,?,?,?)",
                    student, name, mail, hash);
            return users.find(c, id);
        });
        session.authenticate(registered.id(), attempt);
        return registered;
    }

    public User login(String identifier, char[] password) {
        long attempt = session.beginAuthentication();
        String key = required(identifier, "Student ID or email", 254);
        String sql = key.contains("@") ? "SELECT * FROM users WHERE email=? COLLATE NOCASE"
                : "SELECT * FROM users WHERE student_id=? COLLATE NOCASE";
        User authenticated = db(c -> {
            try (var p = Sql.prepare(c, sql, key); var r = p.executeQuery()) {
                if (!r.next() || password == null || !Passwords.verify(password, r.getString("password_hash"))) {
                    throw invalid("Incorrect student ID/email or password.");
                }
                User user = users.read(r);
                if (user.isSuspended()) {
                    throw new AccessDeniedException("SUSPENDED", "Your account is suspended. Reason: " + user.suspensionReason());
                }
                return user;
            }
        });
        session.authenticate(authenticated.id(), attempt);
        return authenticated;
    }

    public List<Product> browse(String search, String category) {
        return db(c -> {
            access.student(c, access.sessionId());
            return products.list(c, search == null ? "" : search.trim(),
                    category == null || category.equals("All") ? "" : category, null);
        });
    }

    public List<Product> productsBySeller(long seller) {
        return db(c -> {
            access.seller(c, seller);
            return products.list(c, "", "", seller);
        });
    }

    public Product product(long id) {
        return db(c -> {
            long actor = access.sessionId();
            access.student(c, actor);
            Product product = requireProduct(c, id);
            if (product.sellerId() != actor && !availableForPurchase(c, product)) {
                throw invalid("This listing is currently unavailable.");
            }
            return product;
        });
    }

    public Product saveProduct(long actor, ProductDraft draft, Long id) {
        return saveProduct(actor, draft, id, null);
    }

    /** Editing requires the stock shown when the form opened, so a stale form cannot undo reservations. */
    public Product saveProduct(long actor, ProductDraft draft, Long id, Integer expectedStock) {
        if (draft == null) {
            throw invalid("Enter the listing details.");
        }
        String name = required(draft.name(), "Product name", 120);
        String description = required(draft.description(), "Description", 3000);
        if (draft.priceCentavos() <= 0 || draft.priceCentavos() > 100_000_000L) {
            throw invalid("Enter a price greater than zero and at most ₱1,000,000.");
        }
        if (draft.stock() < 0 || draft.stock() > 1_000_000) {
            throw invalid("Stock must be a whole number between 0 and 1,000,000.");
        }
        if (draft.category() == null || !CATEGORIES.contains(draft.category())) {
            throw invalid("Choose a food category.");
        }
        if (draft.pickupLocations() == null || draft.pickupLocations().isEmpty()
                || draft.pickupLocations().stream().anyMatch(location -> location == null || !PICKUP_LOCATIONS.contains(location))) {
            throw invalid("Choose at least one supported pickup location.");
        }
        String image = draft.imagePath() == null ? "" : draft.imagePath();
        return transaction(c -> {
            access.seller(c, actor);
            long saved;
            if (id == null) {
                saved = Sql.insert(c, """
                        INSERT INTO products(seller_id,name,description,price_centavos,stock,category,image_path)
                        VALUES(?,?,?,?,?,?,?)
                        """, actor, name, description, draft.priceCentavos(), draft.stock(), draft.category(), image);
            } else {
                Product existing = requireProduct(c, id);
                if (existing.sellerId() != actor || !existing.active()) {
                    throw invalid("Only the owner can edit an active listing.");
                }
                if (expectedStock == null || existing.stock() != expectedStock) {
                    throw invalid("The listing's stock may have changed. Reopen the listing before saving so current orders stay reserved.");
                }
                Sql.update(c, """
                        UPDATE products SET name=?,description=?,price_centavos=?,stock=?,category=?,image_path=?,
                        updated_at=CURRENT_TIMESTAMP WHERE id=?
                        """, name, description, draft.priceCentavos(), draft.stock(), draft.category(), image, id);
                saved = id;
                Sql.update(c, "DELETE FROM product_pickup_locations WHERE product_id=?", id);
            }
            for (String location : new LinkedHashSet<>(draft.pickupLocations())) {
                Sql.insert(c, "INSERT INTO product_pickup_locations(product_id,location_name) VALUES(?,?)", saved, location);
            }
            return requireProduct(c, saved);
        });
    }
    public void removeProduct(long actor, long id) {
        transaction(c -> {
            access.seller(c, actor);
            Product product = requireProduct(c, id);
            if (product.sellerId() != actor) {
                throw invalid("Only the owner can remove this listing.");
            }
            Sql.update(c, "UPDATE products SET is_active=0,updated_at=CURRENT_TIMESTAMP WHERE id=?", id);
            return null;
        });
    }

    public Order placeOrder(long buyer, long productId, int quantity, String location) {
        if (quantity < 1) {
            throw invalid("Quantity must be at least 1.");
        }
        if (location == null || location.isBlank()) {
            throw invalid("Choose a pickup location supported by this listing.");
        }
        return transaction(c -> {
            access.student(c, buyer);
            Product product = requireProduct(c, productId);
            if (product.sellerId() == buyer) {
                throw invalid("You cannot order your own food.");
            }
            if (!availableForPurchase(c, product) || product.stock() < quantity) {
                throw invalid("There is not enough stock available.");
            }
            if (!product.pickupLocations().contains(location)) {
                throw invalid("Choose a pickup location supported by this listing.");
            }
            // Reserve stock and insert the order in one transaction so concurrent buyers cannot oversell.
            int changed = Sql.update(c, """
                    UPDATE products SET stock=stock-?,updated_at=CURRENT_TIMESTAMP
                    WHERE id=? AND is_active=1 AND is_hidden=0 AND stock>=?
                    """, quantity, productId, quantity);
            if (changed != 1) {
                throw invalid("There is not enough stock available.");
            }
            long total;
            try {
                total = Math.multiplyExact(product.priceCentavos(), quantity);
            } catch (ArithmeticException e) {
                throw invalid("Order total is too large.");
            }
            long id = Sql.insert(c, """
                    INSERT INTO orders(buyer_id,seller_id,product_id,product_name,image_path,quantity,
                    unit_price_centavos,total_price_centavos,pickup_location,status) VALUES(?,?,?,?,?,?,?,?,?,?)
                    """, buyer, product.sellerId(), productId, product.name(), product.imagePath(), quantity,
                    product.priceCentavos(), total, location, OrderStatus.PENDING.name());
            return orders.find(c, id);
        });
    }

    public List<Order> buyerOrders(long actor) {
        return db(c -> {
            access.student(c, actor);
            return orders.list(c, actor, false);
        });
    }

    public List<Order> sellerOrders(long actor) {
        return db(c -> {
            access.seller(c, actor);
            return orders.list(c, actor, true);
        });
    }

    public void transition(long actor, long orderId, OrderStatus next, String pickupTime) {
        transaction(c -> {
            if (next == OrderStatus.CANCELLED) {
                access.student(c, actor);
            } else {
                access.seller(c, actor);
            }
            Order order = orders.find(c, orderId);
            if (order == null) {
                throw invalid("Order was not found.");
            }
            if (next == null) {
                throw invalid("Choose an order status.");
            }
            OrderStatus current = order.status();
            boolean allowed = next == OrderStatus.CANCELLED
                    ? actor == order.buyerId() && current == OrderStatus.PENDING
                    : actor == order.sellerId() && switch (current) {
                        case PENDING -> next == OrderStatus.ACCEPTED || next == OrderStatus.REJECTED;
                        case ACCEPTED -> next == OrderStatus.PREPARING;
                        case PREPARING -> next == OrderStatus.READY_FOR_PICKUP;
                        case READY_FOR_PICKUP -> next == OrderStatus.COMPLETED;
                        default -> false;
                    };
            if (!allowed) {
                throw invalid("You cannot make this order status change.");
            }
            String time = pickupTime == null || pickupTime.isBlank()
                    ? order.pickupTime() : required(pickupTime, "Pickup time", 120);
            int changed = Sql.update(c, """
                    UPDATE orders SET status=?,pickup_time=?,updated_at=CURRENT_TIMESTAMP
                    WHERE id=? AND status=?
                    """, next.name(), time, orderId, current.name());
            if (changed != 1) {
                throw invalid("Order changed. Refresh and try again.");
            }
            // Only a successful pending cancellation/rejection restores the reservation, exactly once.
            if (next == OrderStatus.CANCELLED || next == OrderStatus.REJECTED) {
                Sql.update(c, "UPDATE products SET stock=stock+?,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                        order.quantity(), order.productId());
            }
            return null;
        });
    }

    public List<Message> messages(long actor, long other) {
        return db(c -> {
            access.student(c, actor);
            requireStudentRecipient(c, other);
            return messages.list(c, actor, other);
        });
    }

    public void sendMessage(long actor, long other, Long productId, String text) {
        String content = required(text, "Message", 3000);
        transaction(c -> {
            access.student(c, actor);
            requireStudentRecipient(c, other);
            if (actor == other) {
                throw invalid("Choose another student to message.");
            }
            if (productId != null) {
                Product product = requireProduct(c, productId);
                if (product.sellerId() != actor && product.sellerId() != other) {
                    throw invalid("This conversation must include the listing seller.");
                }
            }
            Sql.insert(c, "INSERT INTO messages(sender_id,receiver_id,product_id,message_text) VALUES(?,?,?,?)",
                    actor, other, productId, content);
            return null;
        });
    }

    public List<User> contacts(long actor) {
        return db(c -> {
            access.student(c, actor);
            return messages.contacts(c, actor);
        });
    }

    public ProfileCounts profileCounts(long actor) {
        return db(c -> {
            access.student(c, actor);
            return new ProfileCounts(
                    count(c, "SELECT count(*) FROM products WHERE seller_id=? AND is_active=1", actor),
                    count(c, "SELECT count(*) FROM orders WHERE buyer_id=?", actor),
                    count(c, "SELECT count(*) FROM orders WHERE seller_id=?", actor));
        });
    }

    public User updateName(long actor, String name) {
        String value = required(name, "Full name", 120);
        return transaction(c -> {
            access.student(c, actor);
            Sql.update(c, "UPDATE users SET full_name=? WHERE id=?", value, actor);
            return users.find(c, actor);
        });
    }

    public String importImage(Path source) {
        long actor = access.sessionId();
        db(c -> {
            access.seller(c, actor);
            return null;
        });
        if (source == null) {
            throw invalid("Choose an image.");
        }
        if (!Files.isRegularFile(source)) {
            throw invalid("Choose an existing image file.");
        }
        String filename = source.getFileName().toString();
        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!List.of("jpg", "jpeg", "png").contains(extension)) {
            throw invalid("Choose a JPG, JPEG, or PNG photo.");
        }
        try {
            if (Files.size(source) > 10 * 1024 * 1024) {
                throw invalid("Choose a photo smaller than 10 MB.");
            }
            try (var input = ImageIO.createImageInputStream(source.toFile())) {
                if (input == null) {
                    throw invalid("That image could not be opened.");
                }
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) {
                    throw invalid("That image could not be opened.");
                }
                var reader = readers.next();
                try {
                    reader.setInput(input);
                    if ((long) reader.getWidth(0) * reader.getHeight(0) > 25_000_000L) {
                        throw invalid("Choose an image below 25 megapixels.");
                    }
                    if (reader.read(0) == null) {
                        throw invalid("That image could not be opened.");
                    }
                } finally {
                    reader.dispose();
                }
            }
            Path folder = database.directory().resolve("images");
            db(c -> {
                access.seller(c, actor);
                return null;
            });
            Files.createDirectories(folder);
            Path target = folder.resolve(UUID.randomUUID() + "." + extension);
            Files.copy(source, target);
            return target.toString();
        } catch (IOException e) {
            throw invalid("Could not copy that image. Choose another photo.");
        }
    }

    private int count(Connection c, String sql, long actor) throws SQLException {
        try (var p = Sql.prepare(c, sql, actor); var r = p.executeQuery()) {
            r.next();
            return r.getInt(1);
        }
    }

    private Product requireProduct(Connection c, long id) throws SQLException {
        Product product = products.find(c, id);
        if (product == null) {
            throw invalid("That food listing was not found.");
        }
        return product;
    }

    private User requireUser(Connection c, long id) throws SQLException {
        User user = users.find(c, id);
        if (user == null) {
            throw invalid("Student account was not found. Please log in again.");
        }
        return user;
    }

    private User requireStudentRecipient(Connection c, long id) throws SQLException {
        User user = requireUser(c, id);
        if (user.isAdmin()) {
            throw invalid("Marketplace messages are for students only.");
        }
        return user;
    }

    private boolean availableForPurchase(Connection c, Product product) throws SQLException {
        User seller = requireUser(c, product.sellerId());
        return product.active() && !product.hidden() && !seller.isAdmin() && !seller.isSuspended()
                && access.isApproved(c, seller.id());
    }

    private static String required(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw invalid(field + " is required.");
        }
        String result = value.trim();
        if (result.length() > max) {
            throw invalid(field + " must be at most " + max + " characters.");
        }
        return result;
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }

    @FunctionalInterface
    private interface Work<T> {
        T run(Connection c) throws SQLException;
    }

    private <T> T db(Work<T> work) {
        try (Connection c = database.connect()) {
            return work.run(c);
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    private <T> T transaction(Work<T> work) {
        try (Connection c = database.connect(); Statement statement = c.createStatement()) {
            // Acquire the writer reservation before reading stock or order state.
            statement.execute("BEGIN IMMEDIATE");
            try {
                T result = work.run(c);
                statement.execute("COMMIT");
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    statement.execute("ROLLBACK");
                } catch (SQLException rollback) {
                    e.addSuppressed(rollback);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    private IllegalArgumentException databaseError(SQLException e) {
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (message.contains("UNIQUE constraint failed: users")) {
            return invalid("That student ID or email is already registered.");
        }
        return new IllegalArgumentException("Could not save or load campus data. Please try again.", e);
    }
}
