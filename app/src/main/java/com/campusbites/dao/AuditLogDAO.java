package com.campusbites.dao;

import com.campusbites.model.AuditLog;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class AuditLogDAO {
    public void append(Connection c, long admin, String action, String type, long target,
            String reason, String oldValue, String newValue) throws SQLException {
        Sql.insert(c, """
                INSERT INTO admin_logs(admin_id,action,target_type,target_id,reason,old_value,new_value)
                VALUES(?,?,?,?,?,?,?)
                """, admin, action, type, target, reason, oldValue, newValue);
    }

    public List<AuditLog> list(Connection c) throws SQLException {
        List<AuditLog> result = new ArrayList<>();
        try (var p = Sql.prepare(c, """
                SELECT l.*,u.full_name admin_name FROM admin_logs l JOIN users u ON u.id=l.admin_id
                ORDER BY l.created_at DESC,l.id DESC
                """); var r = p.executeQuery()) {
            while (r.next()) {
                result.add(new AuditLog(r.getLong("id"), r.getLong("admin_id"), r.getString("admin_name"),
                        r.getString("action"), r.getString("target_type"), r.getLong("target_id"),
                        r.getString("reason"), r.getString("created_at")));
            }
        }
        return result;
    }
}
