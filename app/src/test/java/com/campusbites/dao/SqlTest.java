package com.campusbites.dao;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SqlTest {
    @Test void failedParameterBindingClosesStatementAndPreservesOriginalFailure() {
        AtomicBoolean closed = new AtomicBoolean();
        SQLException bindingFailure = new SQLException("Test binding failure");
        SQLException closeFailure = new SQLException("Test close failure");
        PreparedStatement statement = (PreparedStatement) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{PreparedStatement.class}, (proxy, method, args) -> {
                    if (method.getName().equals("setObject")) throw bindingFailure;
                    if (method.getName().equals("close")) {
                        closed.set(true);
                        throw closeFailure;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        Connection connection = (Connection) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                    if (method.getName().equals("prepareStatement")) return statement;
                    throw new UnsupportedOperationException(method.getName());
                });

        SQLException failure = assertThrows(SQLException.class,
                () -> Sql.prepare(connection, "SELECT ?", "value"));
        assertTrue(closed.get());
        assertSame(bindingFailure, failure);
        assertArrayEquals(new Throwable[]{closeFailure}, failure.getSuppressed());
    }
}
