package lol.pyr.znpcsplus.storage.sqlite;
import lol.pyr.znpcsplus.storage.database.Database;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.logging.Logger;

public class SQLite extends Database {
    private final File file;

    public SQLite(File file, Logger logger) {
        super(logger);
        this.file = file;
    }

    @Override
    public Connection getConnection() throws SQLException {
        if (connection != null && !connection.isClosed()) return connection;
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException exception) {
            throw new SQLException("SQLite JDBC library not found", exception);
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        return connection;
    }
}
