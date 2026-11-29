package lk.oceanview.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database {
    private final String jdbcUrl;

    public Database(String databasePath) {
        this("jdbc:sqlite:" + databasePath, true);
    }

    public static Database usingJdbcUrl(String jdbcUrl) {
        return new Database(jdbcUrl, true);
    }

    private Database(String jdbcUrl, boolean ignored) {
        this.jdbcUrl = jdbcUrl;
    }

    public Connection connect() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        }
        return connection;
    }

    public void initialize() throws SQLException {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS reservations (
                        reservation_number TEXT PRIMARY KEY,
                        guest_name TEXT NOT NULL,
                        address TEXT NOT NULL,
                        contact_number TEXT NOT NULL,
                        room_type TEXT NOT NULL,
                        check_in TEXT NOT NULL,
                        check_out TEXT NOT NULL,
                        rate_per_night INTEGER NOT NULL CHECK (rate_per_night > 0),
                        created_at TEXT NOT NULL,
                        CHECK (check_in < check_out)
                    )
                    """);
            statement.execute("""
                    CREATE INDEX IF NOT EXISTS idx_reservations_room_dates
                    ON reservations(room_type, check_in, check_out)
                    """);
        }
        addColumnIfMissing("email", "TEXT NOT NULL DEFAULT ''");
        addColumnIfMissing("adults", "INTEGER NOT NULL DEFAULT 2");
        addColumnIfMissing("children", "INTEGER NOT NULL DEFAULT 0");
        addColumnIfMissing("meal_plan", "TEXT NOT NULL DEFAULT 'ROOM_ONLY'");
        addColumnIfMissing("booking_comments", "TEXT NOT NULL DEFAULT ''");
        addColumnIfMissing("internal_comments", "TEXT NOT NULL DEFAULT ''");
        addColumnIfMissing("payment_option", "TEXT NOT NULL DEFAULT 'HOTEL_COLLECT'");
        addColumnIfMissing("room_quantity", "INTEGER NOT NULL DEFAULT 1");
    }

    private void addColumnIfMissing(String column, String definition) throws SQLException {
        try (Connection connection = connect(); Statement statement = connection.createStatement();
             var columns = statement.executeQuery("PRAGMA table_info(reservations)")) {
            while (columns.next()) {
                if (column.equals(columns.getString("name"))) {
                    return;
                }
            }
        }
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE reservations ADD COLUMN " + column + " " + definition);
        }
    }
}
