package com.campusbites.dao;
import com.campusbites.model.Order;
import com.campusbites.model.OrderStatus;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class OrderDAO {
    private static final String SELECT = """
            SELECT o.*,b.full_name buyer_name,s.full_name seller_name FROM orders o
            JOIN users b ON o.buyer_id=b.id JOIN users s ON o.seller_id=s.id
            """;

    public Order find(Connection c, long id) throws SQLException {
        try (var p = Sql.prepare(c, SELECT + "WHERE o.id=?", id); var r = p.executeQuery()) {
            return r.next() ? read(r) : null;
        }
    }

    public List<Order> all(Connection c) throws SQLException {
        try (var p = Sql.prepare(c, SELECT + " ORDER BY o.created_at DESC,o.id DESC"); var r = p.executeQuery()) {
            List<Order> result = new ArrayList<>();
            while (r.next()) {
                result.add(read(r));
            }
            return result;
        }
    }

    public List<Order> list(Connection c, long actor, boolean sales) throws SQLException {
        String sql = SELECT + (sales ? "WHERE o.seller_id=?" : "WHERE o.buyer_id=?")
                + " ORDER BY o.created_at DESC,o.id DESC";
        try (var p = Sql.prepare(c, sql, actor); var r = p.executeQuery()) {
            List<Order> result = new ArrayList<>();
            while (r.next()) {
                result.add(read(r));
            }
            return result;
        }
    }

    private Order read(ResultSet r) throws SQLException {
        return new Order(r.getLong("id"), r.getLong("buyer_id"), r.getLong("seller_id"), r.getLong("product_id"),
                r.getString("product_name"), r.getString("buyer_name"), r.getString("seller_name"), r.getString("image_path"),
                r.getInt("quantity"), r.getLong("unit_price_centavos"), r.getLong("total_price_centavos"),
                r.getString("pickup_location"), r.getString("pickup_time"), OrderStatus.valueOf(r.getString("status")),
                r.getString("created_at"));
    }
}
