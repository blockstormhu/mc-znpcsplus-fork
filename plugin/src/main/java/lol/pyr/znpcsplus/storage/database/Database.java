package lol.pyr.znpcsplus.storage.database;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class Database {
    protected final Logger logger;
    protected Connection connection;

    public Database(Logger logger) {
        this.logger = logger;
    }

    /**
     * @return the open connection, a new one is made if the old one is gone
     */
    public abstract Connection getConnection() throws SQLException;

    public boolean tableExists(String tableName) throws SQLException {
        try (Statement statement = getConnection().createStatement()) {
            statement.executeQuery("SELECT * FROM " + tableName + " WHERE 1 = 0").close();
            return true;
        } catch (SQLException exception) {
            return false;
        }
    }

    public void executeUpdate(String sql) throws SQLException {
        try (Statement statement = getConnection().createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    public void close() {
        try {
            if (connection != null) connection.close();
        } catch (SQLException exception) {
            logger.log(Level.SEVERE, "An error occurred while closing the connection", exception);
        }
    }
}
