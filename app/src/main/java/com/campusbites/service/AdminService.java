package com.campusbites.service;

import com.campusbites.database.Database;
import com.campusbites.dao.AuditLogDAO;
import com.campusbites.dao.OrderDAO;
import com.campusbites.dao.ProductDAO;
import com.campusbites.dao.SellerApplicationDAO;
import com.campusbites.dao.Sql;
import com.campusbites.dao.UserDAO;
import com.campusbites.model.AuditLog;
import com.campusbites.model.DashboardCounts;
import com.campusbites.model.Order;
import com.campusbites.model.Product;
import com.campusbites.model.SellerProfile;
import com.campusbites.model.User;
import com.campusbites.util.Passwords;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Administration never invokes student shopping actions or changes an order's business state. */
final class AdminService extends ServiceSupport {
    private final UserDAO users = new UserDAO();
    private final ProductDAO products = new ProductDAO();
    private final AuditLogDAO logs = new AuditLogDAO();

    AdminService(Database database, AccessPolicy access) {
        super(database, access);
    }

    boolean hasAdmin() {
        return read(c -> count(c, "SELECT count(*) FROM users WHERE role='ADMIN'") > 0);
    }

    User setup(String fullName, String username, String email, char[] password) {
        String name = required(fullName, "Administrator name", 120);
        String login = required(username, "Administrator username", 60);
        String mail = required(email, "Administrator email", 254).toLowerCase(java.util.Locale.ROOT);
        if (login.contains("@")) {
            throw new IllegalArgumentException("Use a username without @. You may also log in using the email address.");
        }
        if (!Pattern.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+", mail)) {
            throw new IllegalArgumentException("Enter a valid administrator email address.");
        }
        validateNewPassword(password);
        String hash = Passwords.hash(password);
        return write(c -> {
            if (count(c, "SELECT count(*) FROM users WHERE role='ADMIN'") != 0) {
                throw new IllegalArgumentException("An administrator is already configured. Log in using that account.");
            }
            try (var p = Sql.prepare(c, "SELECT 1 FROM users WHERE student_id=? COLLATE NOCASE OR email=? COLLATE NOCASE", login, mail); var r = p.executeQuery()) {
                if (r.next()) {
                    throw new IllegalArgumentException("That username or email is already registered. Choose a separate administrator identity.");
                }
            }
            long id = Sql.insert(c, "INSERT INTO users(student_id,full_name,email,password_hash,role) VALUES(?,?,?,?,'ADMIN')", login, name, mail, hash);
            return users.find(c, id);
        });
    }

    void changePassword(long actor, char[] current, char[] replacement) {
        validateNewPassword(replacement);
        write(c -> {
            access.admin(c, actor);
            try (var p = Sql.prepare(c, "SELECT password_hash FROM users WHERE id=?", actor); var r = p.executeQuery()) {
                if (!r.next() || current == null || !Passwords.verify(current, r.getString(1))) {
                    throw new IllegalArgumentException("Your current password is incorrect.");
                }
            }
            Sql.update(c, "UPDATE users SET password_hash=? WHERE id=?", Passwords.hash(replacement), actor);
            return null;
        });
    }

    List<User> students(long actor, String search) {
        String query = search == null ? "" : search.trim();
        return read(c -> {
            access.admin(c, actor);
            try (var p = Sql.prepare(c, """
                    SELECT * FROM users WHERE role='STUDENT' AND
                    (instr(lower(full_name),lower(?))>0 OR instr(lower(student_id),lower(?))>0
                    OR instr(lower(email),lower(?))>0) ORDER BY full_name,id
                    """, query, query, query); var r = p.executeQuery()) {
                List<User> result = new ArrayList<>();
                while (r.next()) {
                    result.add(users.read(r));
                }
                return result;
            }
        });
    }

    Map<Long, SellerProfile> sellerStatuses(long actor) {
        return read(c -> {
            access.admin(c, actor);
            Map<Long, SellerProfile> result = new LinkedHashMap<>();
            try (var p = Sql.prepare(c, """
                    SELECT u.id,sp.user_id approved_id,sp.shop_name approved_shop,sp.approved_at,
                    a.status,a.rejection_reason,a.shop_name,a.submitted_at,a.reviewed_at
                    FROM users u LEFT JOIN seller_profiles sp ON sp.user_id=u.id
                    LEFT JOIN seller_applications a ON a.id=(SELECT max(last.id) FROM seller_applications last WHERE last.user_id=u.id)
                    WHERE u.role='STUDENT' ORDER BY u.id
                    """); var r = p.executeQuery()) {
                while (r.next()) {
                    long id = r.getLong("id");
                    if (r.getObject("approved_id") != null) {
                        result.put(id, new SellerProfile(id, "APPROVED", "", r.getString("approved_shop"), r.getString("approved_at")));
                    } else if (r.getString("status") != null) {
                        String date = r.getString("reviewed_at") == null ? r.getString("submitted_at") : r.getString("reviewed_at");
                        result.put(id, new SellerProfile(id, r.getString("status"), r.getString("rejection_reason"), r.getString("shop_name"), date));
                    } else {
                        result.put(id, new SellerProfile(id, "NOT_APPLIED", "", "", ""));
                    }
                }
            }
            return result;
        });
    }

    List<Product> products(long actor, String search) {
        String query = search == null ? "" : search.trim();
        return read(c -> {
            access.admin(c, actor);
            List<Product> result = new ArrayList<>();
            try (var p = Sql.prepare(c, """
                    SELECT p.id FROM products p JOIN users u ON u.id=p.seller_id
                    WHERE instr(lower(p.name),lower(?))>0 OR instr(lower(u.full_name),lower(?))>0 ORDER BY p.id DESC
                    """, query, query); var r = p.executeQuery()) {
                while (r.next()) {
                    result.add(products.find(c, r.getLong(1)));
                }
            }
            return result;
        });
    }

    List<Order> orders(long actor) {
        return read(c -> {
            access.admin(c, actor);
            return new OrderDAO().all(c);
        });
    }

    List<AuditLog> logs(long actor) {
        return read(c -> {
            access.admin(c, actor);
            return logs.list(c);
        });
    }

    DashboardCounts counts(long actor) {
        return read(c -> {
            access.admin(c, actor);
            return new DashboardCounts(
                    count(c, "SELECT count(*) FROM users WHERE role='STUDENT'"),
                    count(c, "SELECT count(*) FROM users WHERE role='STUDENT' AND account_status='SUSPENDED'"),
                    count(c, "SELECT count(*) FROM seller_applications WHERE status='PENDING'"),
                    count(c, "SELECT count(*) FROM seller_profiles"),
                    count(c, """
                            SELECT count(*) FROM products p JOIN users u ON u.id=p.seller_id
                            WHERE p.is_active=1 AND p.stock>0 AND p.is_hidden=0
                            AND u.role='STUDENT' AND u.account_status='ACTIVE'
                            AND EXISTS(SELECT 1 FROM seller_profiles sp WHERE sp.user_id=u.id)
                            """),
                    count(c, "SELECT count(*) FROM products WHERE is_hidden=1"),
                    count(c, "SELECT count(*) FROM orders"),
                    count(c, "SELECT count(*) FROM orders WHERE status='PENDING'"),
                    count(c, "SELECT count(*) FROM orders WHERE status='COMPLETED'"));
        });
    }

    void setSuspended(long actor, long target, boolean suspend, String reason) {
        String explanation = suspend ? required(reason, "Suspension reason", 2000) : optionalReason(reason);
        write(c -> {
            access.admin(c, actor);
            User student = users.find(c, target);
            if (student == null || student.isAdmin()) {
                throw new IllegalArgumentException("Only student accounts can be suspended or reactivated.");
            }
            if (student.isSuspended() == suspend) {
                throw new IllegalArgumentException(suspend ? "This account is already suspended." : "This account is already active.");
            }
            if (suspend) {
                Sql.update(c, """
                        UPDATE users SET account_status='SUSPENDED',suspension_reason=?,suspended_at=CURRENT_TIMESTAMP,suspended_by=? WHERE id=?
                        """, explanation, actor, target);
            } else {
                Sql.update(c, "UPDATE users SET account_status='ACTIVE',suspension_reason='',suspended_at=NULL,suspended_by=NULL WHERE id=?", target);
            }
            logs.append(c, actor, suspend ? "SUSPEND_STUDENT" : "REACTIVATE_STUDENT", "USER", target, explanation,
                    student.accountStatus() + (student.suspensionReason().isBlank() ? "" : ": " + student.suspensionReason()),
                    suspend ? "SUSPENDED: " + explanation : "ACTIVE");
            return null;
        });
    }

    void setHidden(long actor, long id, boolean hidden, String reason) {
        String explanation = hidden ? required(reason, "Moderation reason", 2000) : optionalReason(reason);
        write(c -> {
            access.admin(c, actor);
            Product product = products.find(c, id);
            if (product == null) {
                throw new IllegalArgumentException("That listing was not found.");
            }
            if (product.hidden() == hidden) {
                throw new IllegalArgumentException(hidden ? "This listing is already hidden." : "This listing is not hidden.");
            }
            // Moderation is independent of seller removal; restoring never reactivates a removed listing.
            Sql.update(c, """
                    UPDATE products SET is_hidden=?,moderation_reason=?,moderated_at=CURRENT_TIMESTAMP,moderated_by=? WHERE id=?
                    """, hidden ? 1 : 0, hidden ? explanation : "", actor, id);
            logs.append(c, actor, hidden ? "HIDE_LISTING" : "RESTORE_LISTING", "PRODUCT", id, explanation,
                    (product.hidden() ? "HIDDEN: " + product.moderationReason() : "VISIBLE") + "; active=" + product.active(),
                    (hidden ? "HIDDEN: " + explanation : "VISIBLE") + "; active=" + product.active());
            return null;
        });
    }

    private static void validateNewPassword(char[] password) {
        if (password == null || password.length < 8 || password.length > 128) {
            throw new IllegalArgumentException("Use a password with 8 to 128 characters.");
        }
    }

    private static String optionalReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return "";
        }
        return required(reason, "Reason", 2000);
    }

    private int count(Connection c, String sql) throws SQLException {
        try (var p = Sql.prepare(c, sql); var r = p.executeQuery()) {
            r.next();
            return r.getInt(1);
        }
    }
}
