package lol.pyr.znpcsplus.storage.mysql;
import lol.pyr.znpcsplus.storage.database.Database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Logger;

public class MySQL extends Database {
    private static final int VALIDATION_TIMEOUT_SECONDS = 5;

    private final String connectionURL;
    private final Properties properties = new Properties();

    public MySQL(String connectionURL, String username, String password, Logger logger) {
        super(logger);
        this.connectionURL = connectionURL;
        properties.setProperty("user", username);
        properties.setProperty("password", password);
        properties.setProperty("connectTimeout", "5000");
        properties.setProperty("socketTimeout", "60000");
        properties.setProperty("sessionVariables", "innodb_lock_wait_timeout=5");
    }

    @Override
    public Connection getConnection() throws SQLException {
        // The server closes idle connections, the driver only notices that when it asks
        if (connection != null && !connection.isClosed() && (!connection.getAutoCommit() || connection.isValid(VALIDATION_TIMEOUT_SECONDS))) return connection;
        close();
        loadDriver();
        connection = DriverManager.getConnection(connectionURL, properties);
        return connection;
    }

    private void loadDriver() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException modern) {
            try {
                Class.forName("com.mysql.jdbc.Driver"); // Older servers
            } catch (ClassNotFoundException legacy) {
                throw new SQLException("MySQL JDBC library not found", legacy);
            }
        }
    }
}
