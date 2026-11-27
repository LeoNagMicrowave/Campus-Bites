package com.campusbites.dao;
import com.campusbites.model.Product;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class ProductDAO {
    public List<Product> list(Connection c, String search, String category, Long seller) throws SQLException {
        String sql = "SELECT p.*,u.full_name seller_name FROM products p JOIN users u ON p.seller_id=u.id WHERE "
                + (seller == null ? """
                        p.is_active=1 AND p.stock>0 AND p.is_hidden=0 AND u.account_status='ACTIVE'
                        AND u.role='STUDENT' AND EXISTS(SELECT 1 FROM seller_profiles sp WHERE sp.user_id=u.id)
                        AND (instr(lower(p.name),lower(?))>0 OR instr(lower(u.full_name),lower(?))>0)
                        AND (?='' OR p.category=?)
                        """ : "p.is_active=1 AND p.seller_id=?")
                + " ORDER BY p.id DESC";
        try (var p = seller == null ? Sql.prepare(c, sql, search, search, category, category)
                : Sql.prepare(c, sql, seller); var r = p.executeQuery()) {
            List<Product> result = new ArrayList<>();
            while (r.next()) {
                result.add(read(c, r));
            }
            return result;
        }
    }

    public Product find(Connection c, long id) throws SQLException {
        String sql = "SELECT p.*,u.full_name seller_name FROM products p JOIN users u ON u.id=p.seller_id WHERE p.id=?";
        try (var p = Sql.prepare(c, sql, id); var r = p.executeQuery()) {
            return r.next() ? read(c, r) : null;
        }
    }

    private Product read(Connection c, ResultSet r) throws SQLException {
        List<String> locations = new ArrayList<>();
        String sql = "SELECT location_name FROM product_pickup_locations WHERE product_id=? ORDER BY id";
        try (var p = Sql.prepare(c, sql, r.getLong("id")); var l = p.executeQuery()) {
            while (l.next()) {
                locations.add(l.getString(1));
            }
        }
        return new Product(r.getLong("id"), r.getLong("seller_id"), r.getString("seller_name"), r.getString("name"),
                r.getString("description"), r.getLong("price_centavos"), r.getInt("stock"), r.getString("category"),
                r.getString("image_path"), r.getInt("is_active") == 1, List.copyOf(locations),
                r.getInt("is_hidden") == 1, r.getString("moderation_reason"));
    }
}
