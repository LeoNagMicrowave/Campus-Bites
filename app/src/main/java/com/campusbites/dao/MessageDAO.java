package com.campusbites.dao;
import com.campusbites.model.Message;
import com.campusbites.model.User;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class MessageDAO {
    public List<Message> list(Connection c, long actor, long other) throws SQLException {
        String sql = """
                SELECT m.*,u.full_name FROM messages m JOIN users u ON u.id=m.sender_id
                WHERE (sender_id=? AND receiver_id=?) OR (sender_id=? AND receiver_id=?) ORDER BY m.id
                """;
        try (var p = Sql.prepare(c, sql, actor, other, other, actor); var r = p.executeQuery()) {
            List<Message> result = new ArrayList<>();
            while (r.next()) {
                long product = r.getLong("product_id");
                Long productId = r.wasNull() ? null : product;
                result.add(new Message(r.getLong("id"), r.getLong("sender_id"), r.getLong("receiver_id"), productId,
                        r.getString("full_name"), r.getString("message_text"), r.getString("sent_at")));
            }
            return result;
        }
    }

    public List<User> contacts(Connection c, long actor) throws SQLException {
        String sql = """
                SELECT DISTINCT u.id,u.full_name FROM users u JOIN messages m
                ON (u.id=m.sender_id AND m.receiver_id=?) OR (u.id=m.receiver_id AND m.sender_id=?)
                ORDER BY u.full_name
                """;
        try (var p = Sql.prepare(c, sql, actor, actor); var r = p.executeQuery()) {
            List<User> result = new ArrayList<>();
            while (r.next()) {
                // Conversations only need a participant's public display name and identifier.
                result.add(new User(r.getLong("id"), "", r.getString("full_name"), "", "STUDENT", "", "", ""));
            }
            return result;
        }
    }
}
