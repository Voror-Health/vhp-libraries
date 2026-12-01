package org.voror.common.db;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Function;

public class TransactionTemplate {

    private final Connection connection;

    public TransactionTemplate(Connection connection) {
        this.connection = connection;
    }

    public <T> T execute(Function<SqlExecutor, T> callback) throws SQLException {
        boolean autoCommit = connection.getAutoCommit();
        try {
            connection.setAutoCommit(false);
            SqlExecutor executor = new SqlExecutor(connection);
            T result = callback.apply(executor);
            connection.commit();
            return result;
        } catch (RuntimeException | SQLException e) {
            // Roll back on ANY failure. Without this, an unchecked exception from the
            // callback would fall through to the finally block, where resetting
            // autoCommit=true silently COMMITS the partial transaction (JDBC semantics).
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }
}
