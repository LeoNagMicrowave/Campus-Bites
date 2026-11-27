package com.campusbites.service;

import com.campusbites.database.Database;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Short-lived connections and atomic write boundaries for the administration modules. */
abstract class ServiceSupport {
    protected final Database database;
    protected final AccessPolicy access;

    ServiceSupport(Database database, AccessPolicy access) {
        this.database = database;
        this.access = access;
    }

    @FunctionalInterface
    protected interface Work<T> {
        T run(Connection c) throws SQLException;
    }

    protected <T> T read(Work<T> work) {
        try (Connection c = database.connect()) {
            return work.run(c);
        } catch (SQLException e) {
            throw new IllegalArgumentException("Could not load campus data. Please try again.", e);
        }
    }

    protected <T> T write(Work<T> work) {
        try (Connection c = database.connect(); Statement s = c.createStatement()) {
            s.execute("BEGIN IMMEDIATE");
            try {
                T result = work.run(c);
                s.execute("COMMIT");
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    s.execute("ROLLBACK");
                } catch (SQLException rollback) {
                    e.addSuppressed(rollback);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalArgumentException("Could not save campus data. Please refresh and try again.", e);
        }
    }

    protected static String required(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required.");
        }
        String result = value.trim();
        if (result.length() > max) {
            throw new IllegalArgumentException(field + " must be at most " + max + " characters.");
        }
        return result;
    }
}
