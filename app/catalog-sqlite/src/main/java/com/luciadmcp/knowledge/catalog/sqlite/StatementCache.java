package com.luciadmcp.knowledge.catalog.sqlite;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Prepared statements of one connection, kept for its lifetime: a store's per-row SQL is compiled once instead of
 * once per row. {@link #prepare} hands out a view whose {@code close()} only clears the parameters, so callers keep
 * their try-with-resources. A statement already in use (a nested call with the same SQL) gets a fresh one.
 * {@link #close()} closes the kept statements; call it before the connection closes.
 */
final class StatementCache implements AutoCloseable {
    private final Connection db;
    private final Map<String, PreparedStatement> kept = new HashMap<>();
    private final Set<String> inUse = new HashSet<>();

    StatementCache(Connection db) { this.db = db; }

    synchronized PreparedStatement prepare(String sql) throws SQLException {
        if (inUse.contains(sql)) return db.prepareStatement(sql);
        PreparedStatement statement = kept.get(sql);
        if (statement == null) { statement = db.prepareStatement(sql); kept.put(sql, statement); }
        inUse.add(sql);
        PreparedStatement target = statement;
        boolean[] closed = {false};
        return (PreparedStatement) Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(), new Class<?>[] {PreparedStatement.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "close" -> {
                            if (!closed[0]) { closed[0] = true; release(sql, target); }
                            return null;
                        }
                        case "isClosed" -> { return closed[0]; }
                        default -> {
                            if (closed[0]) throw new SQLException("statement is closed");
                            try { return method.invoke(target, args); }
                            catch (InvocationTargetException e) { throw e.getCause(); }
                        }
                    }
                });
    }

    private synchronized void release(String sql, PreparedStatement target) throws SQLException {
        inUse.remove(sql);
        target.clearParameters();
    }

    @Override public synchronized void close() throws SQLException {
        SQLException failure = null;
        for (var statement : kept.values())
            try { statement.close(); } catch (SQLException e) { if (failure == null) failure = e; else failure.addSuppressed(e); }
        kept.clear(); inUse.clear();
        if (failure != null) throw failure;
    }
}
