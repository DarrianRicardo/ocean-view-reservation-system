package lk.oceanview.repository;

import lk.oceanview.db.Database;
import lk.oceanview.model.Reservation;
import lk.oceanview.model.RoomType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ReservationRepository {
    private final Database database;

    public ReservationRepository(Database database) {
        this.database = database;
    }

    public synchronized Reservation create(Reservation reservation) throws SQLException {
        try (Connection connection = database.connect()) {
            connection.setAutoCommit(false);
            try {
                int occupied = countOverlapping(connection, reservation.roomType(),
                        reservation.checkIn(), reservation.checkOut());
                if (occupied + reservation.roomQuantity() > reservation.roomType().inventory()) {
                    throw new RoomUnavailableException();
                }
                try (PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO reservations
                        (reservation_number, guest_name, address, contact_number, room_type,
                         check_in, check_out, rate_per_night, created_at, email, adults, children,
                         meal_plan, booking_comments, internal_comments, payment_option, room_quantity)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)) {
                    statement.setString(1, reservation.reservationNumber());
                    statement.setString(2, reservation.guestName());
                    statement.setString(3, reservation.address());
                    statement.setString(4, reservation.contactNumber());
                    statement.setString(5, reservation.roomType().name());
                    statement.setString(6, reservation.checkIn().toString());
                    statement.setString(7, reservation.checkOut().toString());
                    statement.setInt(8, reservation.ratePerNightLkr());
                    statement.setString(9, reservation.createdAt().toString());
                    statement.setString(10, reservation.email());
                    statement.setInt(11, reservation.adults());
                    statement.setInt(12, reservation.children());
                    statement.setString(13, reservation.mealPlan());
                    statement.setString(14, reservation.bookingComments());
                    statement.setString(15, reservation.internalComments());
                    statement.setString(16, reservation.paymentOption());
                    statement.setInt(17, reservation.roomQuantity());
                    statement.executeUpdate();
                }
                connection.commit();
                return reservation;
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }

    public Optional<Reservation> findByNumber(String reservationNumber) throws SQLException {
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT * FROM reservations WHERE reservation_number = ?
                     """)) {
            statement.setString(1, reservationNumber);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
        }
    }

    public List<Reservation> findAll() throws SQLException {
        List<Reservation> reservations = new ArrayList<>();
        try (Connection connection = database.connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT * FROM reservations ORDER BY check_in, guest_name
                     """)) {
            while (result.next()) {
                reservations.add(map(result));
            }
        }
        return reservations;
    }

    public long countAll() throws SQLException {
        try (Connection connection = database.connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM reservations")) {
            result.next();
            return result.getLong(1);
        }
    }

    public long countActiveOn(LocalDate date) throws SQLException {
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT COALESCE(SUM(room_quantity), 0) FROM reservations WHERE check_in <= ? AND check_out > ?
                     """)) {
            statement.setString(1, date.toString());
            statement.setString(2, date.toString());
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getLong(1);
            }
        }
    }

    public long totalBookedRevenueLkr() throws SQLException {
        try (Connection connection = database.connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT COALESCE(SUM(
                         (julianday(check_out) - julianday(check_in)) * rate_per_night * room_quantity
                     ), 0) FROM reservations
                     """)) {
            result.next();
            return result.getLong(1);
        }
    }

    private int countOverlapping(Connection connection, RoomType roomType,
                                 LocalDate checkIn, LocalDate checkOut) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COALESCE(SUM(room_quantity), 0) FROM reservations
                WHERE room_type = ? AND check_in < ? AND check_out > ?
                """)) {
            statement.setString(1, roomType.name());
            statement.setString(2, checkOut.toString());
            statement.setString(3, checkIn.toString());
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    private Reservation map(ResultSet result) throws SQLException {
        return new Reservation(
                result.getString("reservation_number"),
                result.getString("guest_name"),
                result.getString("address"),
                result.getString("contact_number"),
                RoomType.valueOf(result.getString("room_type")),
                LocalDate.parse(result.getString("check_in")),
                LocalDate.parse(result.getString("check_out")),
                result.getInt("rate_per_night"),
                result.getInt("room_quantity"),
                Instant.parse(result.getString("created_at")),
                result.getString("email"),
                result.getInt("adults"),
                result.getInt("children"),
                result.getString("meal_plan"),
                result.getString("booking_comments"),
                result.getString("internal_comments"),
                result.getString("payment_option"));
    }
}
