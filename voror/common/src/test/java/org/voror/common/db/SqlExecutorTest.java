package org.voror.common.db;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SqlExecutorTest {

    private HikariDataSource testDataSource;

    @BeforeEach
    void setUp() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=MySQL");
        config.setUsername("sa");
        config.setPassword("");
        config.setPoolName("testpool");
        testDataSource = new HikariDataSource(config);
        DataSourceManager.setDataSourceForTest(testDataSource);
    }

    @AfterEach
    void tearDown() {
        if (testDataSource != null && !testDataSource.isClosed()) {
            testDataSource.close();
        }
        DataSourceManager.setDataSourceForTest(null);
    }

    @Test
    void testQuery() throws SQLException {
        try (Connection conn = testDataSource.getConnection()) {
            conn.createStatement().executeUpdate("DROP TABLE IF EXISTS test_items");
            conn.createStatement().executeUpdate(
                    "CREATE TABLE test_items (id INT PRIMARY KEY, name VARCHAR(100))");
            conn.createStatement().executeUpdate(
                    "INSERT INTO test_items VALUES (1, 'Alice'), (2, 'Bob')");

            SqlExecutor executor = new SqlExecutor(conn);
            List<String> names = executor.query(
                    "SELECT name FROM test_items WHERE id = ?",
                    rs -> rs.getString("name"),
                    1);

            assertEquals(1, names.size());
            assertEquals("Alice", names.get(0));
        }
    }

    @Test
    void testQueryOne() throws SQLException {
        try (Connection conn = testDataSource.getConnection()) {
            conn.createStatement().executeUpdate("DROP TABLE IF EXISTS test_items");
            conn.createStatement().executeUpdate(
                    "CREATE TABLE test_items (id INT PRIMARY KEY, name VARCHAR(100))");
            conn.createStatement().executeUpdate(
                    "INSERT INTO test_items VALUES (1, 'Alice')");

            SqlExecutor executor = new SqlExecutor(conn);
            Optional<String> name = executor.queryOne(
                    "SELECT name FROM test_items WHERE id = ?",
                    rs -> rs.getString("name"),
                    1);

            assertTrue(name.isPresent());
            assertEquals("Alice", name.get());

            Optional<String> missing = executor.queryOne(
                    "SELECT name FROM test_items WHERE id = ?",
                    rs -> rs.getString("name"),
                    999);
            assertTrue(missing.isEmpty());
        }
    }

    @Test
    void testUpdate() throws SQLException {
        try (Connection conn = testDataSource.getConnection()) {
            conn.createStatement().executeUpdate("DROP TABLE IF EXISTS test_items");
            conn.createStatement().executeUpdate(
                    "CREATE TABLE test_items (id INT PRIMARY KEY, name VARCHAR(100))");
            conn.createStatement().executeUpdate(
                    "INSERT INTO test_items VALUES (1, 'Alice')");

            SqlExecutor executor = new SqlExecutor(conn);
            int affected = executor.update(
                    "UPDATE test_items SET name = ? WHERE id = ?",
                    "Bob", 1);

            assertEquals(1, affected);
        }
    }

    @Test
    void testInsertWithKey() throws SQLException {
        try (Connection conn = testDataSource.getConnection()) {
            conn.createStatement().executeUpdate("DROP TABLE IF EXISTS test_items");
            conn.createStatement().executeUpdate(
                    "CREATE TABLE test_items (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100))");

            SqlExecutor executor = new SqlExecutor(conn);
            long key = executor.insertWithKey(
                    "INSERT INTO test_items (name) VALUES (?)",
                    "Alice");

            assertEquals(1, key);
        }
    }

    @Test
    void testTransactionTemplate() throws SQLException {
        try (Connection conn = testDataSource.getConnection()) {
            conn.createStatement().executeUpdate("DROP TABLE IF EXISTS test_items");
            conn.createStatement().executeUpdate(
                    "CREATE TABLE test_items (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100))");

            TransactionTemplate template = new TransactionTemplate(conn);

            template.execute(executor -> {
                try {
                    executor.update("INSERT INTO test_items (name) VALUES (?)", "Alice");
                    executor.update("INSERT INTO test_items (name) VALUES (?)", "Bob");
                } catch (SQLException e) {
                    throw new RuntimeException(e);
                }
                return null;
            });

            SqlExecutor executor = new SqlExecutor(conn);
            List<String> names = executor.query(
                    "SELECT name FROM test_items ORDER BY id",
                    rs -> rs.getString("name"));

            assertEquals(2, names.size());
            assertEquals("Alice", names.get(0));
            assertEquals("Bob", names.get(1));
        }
    }

    @Test
    void testTransactionAutoCommitRestored() throws SQLException {
        try (Connection conn = testDataSource.getConnection()) {
            conn.createStatement().executeUpdate("DROP TABLE IF EXISTS test_items");
            conn.createStatement().executeUpdate(
                    "CREATE TABLE test_items (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100))");

            TransactionTemplate template = new TransactionTemplate(conn);
            assertTrue(conn.getAutoCommit());

            template.execute(executor -> {
                try {
                    executor.update("INSERT INTO test_items (name) VALUES (?)", "Alice");
                } catch (SQLException e) {
                    throw new RuntimeException(e);
                }
                return null;
            });

            assertTrue(conn.getAutoCommit());

            SqlExecutor executor = new SqlExecutor(conn);
            List<String> names = executor.query(
                    "SELECT name FROM test_items",
                    rs -> rs.getString("name"));

            assertEquals(1, names.size());
            assertEquals("Alice", names.get(0));
        }
    }
}
