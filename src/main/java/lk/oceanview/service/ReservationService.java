package lk.oceanview.service;

import lk.oceanview.model.Bill;
import lk.oceanview.model.NewReservationRequest;
import lk.oceanview.model.Reservation;
import lk.oceanview.model.RoomType;
import lk.oceanview.repository.ReservationRepository;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.regex.Pattern;

public final class ReservationService {
    private static final Pattern CONTACT_NUMBER = Pattern.compile("^[+0-9][0-9 ()-]{6,19}$");
    private static final Pattern EMAIL_ADDRESS = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final java.util.Set<String> MEAL_PLANS =
            java.util.Set.of("ROOM_ONLY", "BREAKFAST", "HALF_BOARD");
    private static final java.util.Set<String> PAYMENT_OPTIONS =
            java.util.Set.of("HOTEL_COLLECT", "NO_PAYMENT_NO_EMAIL");
    private final ReservationRepository repository;

    public ReservationService(ReservationRepository repository) {
        this.repository = repository;
    }

    public Reservation create(NewReservationRequest request) throws SQLException {
        if (request == null) {
            throw new IllegalArgumentException("Reservation details are required");
        }
        String guestName = required(request.guestName(), "Guest name", 100);
        String address = required(request.address(), "Address", 300);
        String contactNumber = required(request.contactNumber(), "Contact number", 25);
        if (!CONTACT_NUMBER.matcher(contactNumber).matches()) {
            throw new IllegalArgumentException("Enter a valid contact number");
        }
        String email = required(request.email(), "Email", 254);
        if (!EMAIL_ADDRESS.matcher(email).matches()) {
            throw new IllegalArgumentException("Enter a valid email address");
        }
        int adults = request.adults() == null ? 2 : request.adults();
        int children = request.children() == null ? 0 : request.children();
        if (adults < 1 || adults > 10 || children < 0 || children > 10) {
            throw new IllegalArgumentException("Enter between 1 and 10 adults and between 0 and 10 children");
        }
        String mealPlan = choice(request.mealPlan(), "ROOM_ONLY", MEAL_PLANS, "meal plan");
        String paymentOption = choice(request.paymentOption(), "HOTEL_COLLECT",
                PAYMENT_OPTIONS, "payment option");
        String bookingComments = optional(request.bookingComments(), "Booking comments", 1000);
        String internalComments = optional(request.internalComments(), "Internal comments", 1000);
        RoomType roomType;
        try {
            roomType = RoomType.valueOf(required(request.roomType(), "Room type", 20)
                    .toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Select a valid room type: STANDARD, DELUXE, or SUITE");
        }
        LocalDate checkIn = parseDate(request.checkIn(), "Check-in date");
        LocalDate checkOut = parseDate(request.checkOut(), "Check-out date");
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights < 1 || nights > 365) {
            throw new IllegalArgumentException("Check-out must be after check-in and the stay cannot exceed 365 nights");
        }
        int roomQuantity = request.roomQuantity() == null ? 1 : request.roomQuantity();
        if (roomQuantity < 1 || roomQuantity > roomType.inventory()) {
            throw new IllegalArgumentException("Room quantity must be between 1 and " + roomType.inventory());
        }

        String reservationNumber = "OVR-" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 10).toUpperCase(Locale.ROOT);
        Reservation reservation = new Reservation(
                reservationNumber, guestName, address, contactNumber, roomType,
                checkIn, checkOut, roomType.nightlyRateLkr(), roomQuantity, java.time.Instant.now(),
                email, adults, children, mealPlan, bookingComments, internalComments, paymentOption);
        return repository.create(reservation);
    }

    public Reservation get(String reservationNumber) throws SQLException {
        if (reservationNumber == null || reservationNumber.isBlank()) {
            throw new IllegalArgumentException("Reservation number is required");
        }
        return repository.findByNumber(reservationNumber.trim())
                .orElseThrow(() -> new NoSuchElementException("Reservation was not found"));
    }

    public List<Reservation> list() throws SQLException {
        return repository.findAll();
    }

    public Bill bill(String reservationNumber) throws SQLException {
        Reservation reservation = get(reservationNumber);
        long nights = ChronoUnit.DAYS.between(reservation.checkIn(), reservation.checkOut());
        return new Bill(reservation.reservationNumber(), reservation.guestName(),
                reservation.roomType().label(), reservation.checkIn().toString(),
                reservation.checkOut().toString(), nights, reservation.roomQuantity(),
                reservation.ratePerNightLkr(),
                nights * reservation.ratePerNightLkr() * reservation.roomQuantity(), "LKR");
    }

    public Map<String, Object> report() throws SQLException {
        return Map.of(
                "reservationCount", repository.countAll(),
                "occupiedRoomsToday", repository.countActiveOn(LocalDate.now()),
                "totalBookedRevenueLkr", repository.totalBookedRevenueLkr(),
                "roomTypes", List.of(RoomType.values()));
    }

    private static String required(String value, String label, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(label + " must be no more than " + maxLength + " characters");
        }
        return normalized;
    }

    private static LocalDate parseDate(String value, String label) {
        try {
            return LocalDate.parse(required(value, label, 10));
        } catch (java.time.format.DateTimeParseException exception) {
            throw new IllegalArgumentException(label + " must use YYYY-MM-DD format");
        }
    }

    private static String choice(String value, String fallback, java.util.Set<String> allowed, String label) {
        String selected = value == null || value.isBlank()
                ? fallback : value.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(selected)) {
            throw new IllegalArgumentException("Select a valid " + label);
        }
        return selected;
    }

    private static String optional(String value, String label, int maxLength) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(label + " must be no more than " + maxLength + " characters");
        }
        return normalized;
    }
}
