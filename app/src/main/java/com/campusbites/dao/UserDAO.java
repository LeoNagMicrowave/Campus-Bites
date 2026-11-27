package com.campusbites.dao;
import com.campusbites.model.User;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class UserDAO {
    public User find(Connection c, long id) throws SQLException {
        try (var p = Sql.prepare(c, "SELECT * FROM users WHERE id=?", id); var r = p.executeQuery()) {
            return r.next() ? read(r) : null;
        }
    }

    public User read(ResultSet r) throws SQLException {
        return new User(r.getLong("id"), r.getString("student_id"), r.getString("full_name"), r.getString("email"),
                r.getString("role"), r.getString("account_status"), r.getString("suspension_reason"), r.getString("created_at"));
    }
}
