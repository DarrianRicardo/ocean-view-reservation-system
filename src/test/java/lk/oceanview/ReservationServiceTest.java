package lk.oceanview;

import lk.oceanview.db.Database;
import lk.oceanview.model.NewReservationRequest;
import lk.oceanview.repository.ReservationRepository;
import lk.oceanview.repository.RoomUnavailableException;
import lk.oceanview.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class ReservationServiceTest {
    @TempDir
    Path tempDir;

    private ReservationService service;

    @BeforeEach
    void setUp() throws SQLException {
        Database database = new Database(tempDir.resolve("hotel.db").toString());
        database.initialize();
        service = new ReservationService(new ReservationRepository(database));
    }

    @Test
    void createsReservationAndCalculatesBillFromNightlyRate() throws SQLException {
        var reservation = service.create(request("STANDARD", "2026-12-01", "2026-12-04"));

        var bill = service.bill(reservation.reservationNumber());

        assertEquals(3, bill.nights());
        assertEquals(12_000, bill.ratePerNightLkr());
        assertEquals(36_000, bill.totalLkr());
        assertEquals("LKR", bill.currency());
        assertEquals(36_000L, service.report().get("totalBookedRevenueLkr"));
    }

    @Test
    void rejectsInvalidDateRanges() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("DELUXE", "2026-12-04", "2026-12-04")));
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("DELUXE", "not-a-date", "2026-12-05")));
    }

    @Test
    void preventsOverbookingTheConfiguredRoomInventory() throws SQLException {
        for (int i = 0; i < 12; i++) {
            service.create(request("STANDARD", "2026-12-01", "2026-12-03"));
        }

        assertThrows(RoomUnavailableException.class,
                () -> service.create(request("STANDARD", "2026-12-02", "2026-12-04")));
    }

    @Test
    void allowsBackToBackBookingsBecauseCheckoutIsExclusive() throws SQLException {
        service.create(request("DELUXE", "2026-12-01", "2026-12-03"));

        var nextGuest = service.create(request("DELUXE", "2026-12-03", "2026-12-05"));

        assertNotNull(nextGuest.reservationNumber());
    }

    private NewReservationRequest request(String roomType, String checkIn, String checkOut) {
        return new NewReservationRequest("Ada Guest", "1 Ocean Road, Galle",
                "+94 77 123 4567", roomType, checkIn, checkOut);
    }
}
