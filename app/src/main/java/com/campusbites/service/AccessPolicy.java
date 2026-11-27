package com.campusbites.service;

import com.campusbites.dao.Sql;
import com.campusbites.dao.UserDAO;
import com.campusbites.model.User;
import java.sql.Connection;
import java.sql.SQLException;

/** Checks both the authenticated principal and fresh database permissions on every service request. */
final class AccessPolicy {
    private final SessionContext session;
    private final UserDAO users = new UserDAO();

    AccessPolicy(SessionContext session) {
        this.session = session;
    }

    long sessionId() {
        Long id = session.userId();
        if (id == null) {
            throw new AccessDeniedException("SESSION_EXPIRED", "Please log in to continue.");
        }
        return id;
    }

    User authenticated(Connection c, long actor) throws SQLException {
        if (sessionId() != actor) {
            throw new AccessDeniedException("SESSION_EXPIRED", "This action does not belong to your current session. Please refresh.");
        }
        User user = users.find(c, actor);
        if (user == null) {
            session.clear();
            throw new AccessDeniedException("SESSION_EXPIRED", "Please log in again.");
        }
        if (user.isSuspended()) {
            throw new AccessDeniedException("SUSPENDED", "Your account is suspended. Reason: " + user.suspensionReason());
        }
        return user;
    }

    User student(Connection c, long actor) throws SQLException {
        User user = authenticated(c, actor);
        if (user.isAdmin()) {
            throw new AccessDeniedException("ROLE", "Administrator accounts cannot use student marketplace actions.");
        }
        return user;
    }

    User admin(Connection c, long actor) throws SQLException {
        User user = authenticated(c, actor);
        if (!user.isAdmin()) {
            throw new AccessDeniedException("ROLE", "Only administrators can use this action.");
        }
        return user;
    }

    User seller(Connection c, long actor) throws SQLException {
        User user = student(c, actor);
        if (!isApproved(c, actor)) {
            throw new AccessDeniedException("SELLER_APPROVAL", "Apply to sell food and wait for administrator approval before using seller actions.");
        }
        return user;
    }

    boolean isApproved(Connection c, long userId) throws SQLException {
        try (var p = Sql.prepare(c, "SELECT 1 FROM seller_profiles WHERE user_id=?", userId); var r = p.executeQuery()) {
            return r.next();
        }
    }
}
