package lk.oceanview;

import lk.oceanview.db.Database;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DatabaseMigrationTest {
    @TempDir
    Path tempDir;

    @Test
    void addsGuestAndPaymentFieldsToExistingReservationTablesWithoutLosingBookings() throws Exception {
        String path = tempDir.resolve("existing-hotel.db").toString();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + path);
             var statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE reservations (
                        reservation_number TEXT PRIMARY KEY,
                        guest_name TEXT NOT NULL,
                        address TEXT NOT NULL,
                        contact_number TEXT NOT NULL,
                        room_type TEXT NOT NULL,
                        check_in TEXT NOT NULL,
                        check_out TEXT NOT NULL,
                        rate_per_night INTEGER NOT NULL,
                        created_at TEXT NOT NULL
                    )
                    """);
            statement.execute("""
                    INSERT INTO reservations VALUES (
                        'OVR-LEGACY', 'Legacy Guest', 'Galle', '+94771234567',
                        'STANDARD', '2026-12-01', '2026-12-02', 12000,
                        '2026-11-29T10:00:00Z'
                    )
                    """);
        }

        Database database = new Database(path);
        database.initialize();
        database.initialize();

        try (var connection = database.connect();
             var statement = connection.prepareStatement("""
                     SELECT guest_name, email, adults, children, meal_plan, payment_option, room_quantity
                     FROM reservations WHERE reservation_number = ?
                     """)) {
            statement.setString(1, "OVR-LEGACY");
            try (var result = statement.executeQuery()) {
                result.next();
                assertEquals("Legacy Guest", result.getString("guest_name"));
                assertEquals("", result.getString("email"));
                assertEquals(2, result.getInt("adults"));
                assertEquals(0, result.getInt("children"));
                assertEquals("ROOM_ONLY", result.getString("meal_plan"));
                assertEquals("HOTEL_COLLECT", result.getString("payment_option"));
                assertEquals(1, result.getInt("room_quantity"));
            }
        }
    }
}
