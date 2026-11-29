    package com.campusbites.dao;

import com.campusbites.model.SellerApplication;
import com.campusbites.model.SellerProfile;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class SellerApplicationDAO {
    private static final String SELECT = """
            SELECT a.*,u.full_name,u.student_id,u.email FROM seller_applications a
            JOIN users u ON u.id=a.user_id
            """;

    public SellerApplication find(Connection c, long id) throws SQLException {
        try (var p = Sql.prepare(c, SELECT + " WHERE a.id=?", id); var r = p.executeQuery()) {
            return r.next() ? read(c, r) : null;
        }
    }

    public List<SellerApplication> list(Connection c, Long owner, String status) throws SQLException {
        String condition = owner == null ? " WHERE (?='' OR a.status=?)" : " WHERE a.user_id=?";
        try (var p = owner == null ? Sql.prepare(c, SELECT + condition + " ORDER BY a.id DESC", status, status)
                : Sql.prepare(c, SELECT + condition + " ORDER BY a.id DESC", owner); var r = p.executeQuery()) {
            List<SellerApplication> result = new ArrayList<>();
            while (r.next()) {
                result.add(read(c, r));
            }
            return result;
        }
    }

    public SellerProfile status(Connection c, long owner) throws SQLException {
        try (var p = Sql.prepare(c, "SELECT * FROM seller_profiles WHERE user_id=?", owner); var r = p.executeQuery()) {
            if (r.next()) {
                return new SellerProfile(owner, "APPROVED", "", r.getString("shop_name"), r.getString("approved_at"));
            }
        }
        try (var p = Sql.prepare(c, """
                SELECT status,rejection_reason,shop_name,submitted_at,reviewed_at
                FROM seller_applications WHERE user_id=? ORDER BY id DESC LIMIT 1
                """, owner); var r = p.executeQuery()) {
            if (!r.next()) {
                return new SellerProfile(owner, "NOT_APPLIED", "", "", "");
            }
            String date = r.getString("reviewed_at") == null ? r.getString("submitted_at") : r.getString("reviewed_at");
            return new SellerProfile(owner, r.getString("status"), r.getString("rejection_reason"),
                    r.getString("shop_name"), date);
        }
    }

    private SellerApplication read(Connection c, ResultSet r) throws SQLException {
        List<String> categories = new ArrayList<>();
        try (var p = Sql.prepare(c, "SELECT category FROM seller_application_categories WHERE application_id=? ORDER BY category", r.getLong("id")); var names = p.executeQuery()) {
            while (names.next()) {
                categories.add(names.getString(1));
            }
        }
        long reviewer = r.getLong("reviewed_by");
        Long reviewedBy = r.wasNull() ? null : reviewer;
        return new SellerApplication(r.getLong("id"), r.getLong("user_id"), r.getString("full_name"),
                r.getString("student_id"), r.getString("email"), r.getString("shop_name"), r.getString("reason"),
                List.copyOf(categories), r.getInt("rules_agreed") == 1, r.getString("status"),
                r.getString("rejection_reason"), r.getString("submitted_at"), r.getString("reviewed_at"), reviewedBy);
    }
}
