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
        assertEquals(1, bill.roomQuantity());
        assertEquals("LKR", bill.currency());
        assertEquals(36_000L, service.report().get("totalBookedRevenueLkr"));
        assertEquals("guest@example.test", reservation.email());
        assertEquals(2, reservation.adults());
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

    @Test
    void storesGuestContactAndBookingDetails() throws SQLException {
        var reservation = service.create(new NewReservationRequest(
                "Ada Guest", "1 Ocean Road, Galle", "+94 77 123 4567",
                "DELUXE", "2026-12-10", "2026-12-12", "ada@example.com",
                2, 1, "BREAKFAST", "Late arrival", "VIP welcome", "HOTEL_COLLECT"));
        var stored = service.get(reservation.reservationNumber());

        assertEquals("ada@example.com", stored.email());
        assertEquals(2, stored.adults());
        assertEquals(1, stored.children());
        assertEquals("BREAKFAST", stored.mealPlan());
        assertEquals("Late arrival", stored.bookingComments());
        assertEquals("VIP welcome", stored.internalComments());
        assertEquals("HOTEL_COLLECT", stored.paymentOption());
    }

    @Test
    void rejectsInvalidEmailAndGuestCounts() {
        var invalidEmail = new NewReservationRequest(
                "Ada Guest", "1 Ocean Road, Galle", "+94 77 123 4567",
                "DELUXE", "2026-12-10", "2026-12-12", "bad-email",
                2, 0, "ROOM_ONLY", "", "", "HOTEL_COLLECT");
        var invalidGuestCount = new NewReservationRequest(
                "Ada Guest", "1 Ocean Road, Galle", "+94 77 123 4567",
                "DELUXE", "2026-12-10", "2026-12-12", "ada@example.com",
                0, 0, "ROOM_ONLY", "", "", "HOTEL_COLLECT");

        assertThrows(IllegalArgumentException.class, () -> service.create(invalidEmail));
        assertThrows(IllegalArgumentException.class, () -> service.create(invalidGuestCount));
    }

    @Test
    void roomQuantityIsPersistedAndIncludedInBill() throws SQLException {
        var reservation = service.create(new NewReservationRequest(
                "Ada Guest", "1 Ocean Road, Galle", "+94 77 123 4567",
                "STANDARD", "2026-12-10", "2026-12-13", "ada@example.com",
                2, 0, "ROOM_ONLY", "", "", "HOTEL_COLLECT", 2));
        var stored = service.get(reservation.reservationNumber());
        var bill = service.bill(reservation.reservationNumber());

        assertEquals(2, stored.roomQuantity());
        assertEquals(2, bill.roomQuantity());
        assertEquals(72_000, bill.totalLkr());
    }

    @Test
    void roomQuantityCannotExceedRemainingInventory() throws SQLException {
        for (int i = 0; i < 11; i++) {
            service.create(request("STANDARD", "2026-12-01", "2026-12-03"));
        }

        var twoRooms = new NewReservationRequest(
                "Ada Guest", "1 Ocean Road, Galle", "+94 77 123 4567",
                "STANDARD", "2026-12-01", "2026-12-03", "ada@example.com",
                2, 0, "ROOM_ONLY", "", "", "HOTEL_COLLECT", 2);
        assertThrows(RoomUnavailableException.class, () -> service.create(twoRooms));
    }

    private NewReservationRequest request(String roomType, String checkIn, String checkOut) {
        return new NewReservationRequest("Ada Guest", "1 Ocean Road, Galle",
                "+94 77 123 4567", roomType, checkIn, checkOut);
    }
}
