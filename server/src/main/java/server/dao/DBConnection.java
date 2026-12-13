package server.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Factory for opening JDBC {@link Connection} instances to the MySQL {@code crisissync_proto} database.
 *
 * <p>Each DAO operation opens and closes its own {@link Connection} (via {@code try-with-resources})
 * so concurrent client requests on separate OCSF+ worker threads never share a single JDBC connection.
 * Credentials are resolved from JVM system properties or environment variables so personal passwords
 * are never hardcoded in source control.
 */
public class DBConnection {

    /** Default local MySQL JDBC URL for the Assignment 2 prototype database. */
    public static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/crisissync_proto?serverTimezone=Asia/Jerusalem&useSSL=false&allowPublicKeyRetrieval=true&connectTimeout=5000&socketTimeout=10000";

    /** Default MySQL username used when no override is provided. */
    public static final String DEFAULT_USER = "root";

    private final String url;
    private final String username;
    private final String password;

    /**
     * Creates a {@code DBConnection} using system properties / environment variables,
     * falling back to local defaults ({@code localhost:3306/crisissync_proto}, user {@code root}).
     */
    public DBConnection() {
        this(
                resolveSetting("crisissync.db.url", "CRISISSYNC_DB_URL", DEFAULT_URL),
                resolveSetting("crisissync.db.user", "CRISISSYNC_DB_USER", DEFAULT_USER),
                resolveSetting("crisissync.db.password", "CRISISSYNC_DB_PASSWORD", "")
        );
    }

    /**
     * Creates a {@code DBConnection} with explicit JDBC connection parameters.
     *
     * @param url      JDBC URL (e.g., {@link #DEFAULT_URL})
     * @param username MySQL username (e.g., {@code "root"})
     * @param password MySQL password
     */
    public DBConnection(String url, String username, String password) {
        this.url = Objects.requireNonNull(url, "JDBC URL must not be null");
        this.username = Objects.requireNonNull(username, "DB username must not be null");
        this.password = password == null ? "" : password;
    }

    /**
     * Opens a new JDBC connection to MySQL.
     * Callers should always wrap the returned connection in a {@code try-with-resources} block.
     *
     * @return open {@link Connection}
     * @throws SQLException if MySQL is unreachable or credentials are invalid
     */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    /**
     * Returns the configured JDBC connection URL.
     *
     * @return JDBC URL string
     */
    public String getUrl() {
        return url;
    }

    /**
     * Returns the configured MySQL username.
     *
     * @return MySQL username
     */
    public String getUsername() {
        return username;
    }

    /**
     * Resolves a configuration value by checking JVM system properties first,
     * then environment variables, and finally falling back to {@code defaultValue}.
     *
     * @param sysProp      JVM system property key (e.g., {@code crisissync.db.password})
     * @param envVar       OS environment variable name (e.g., {@code CRISISSYNC_DB_PASSWORD})
     * @param defaultValue fallback value if neither source is set
     * @return resolved configuration value
     */
    private static String resolveSetting(String sysProp, String envVar, String defaultValue) {
        String value = System.getProperty(sysProp);
        if (value != null && !value.isBlank()) {
            return value;
        }
        value = System.getenv(envVar);
        if (value != null && !value.isBlank()) {
            return value;
        }
        return defaultValue;
    }
}
