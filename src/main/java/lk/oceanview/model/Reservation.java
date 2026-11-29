package lk.oceanview.model;

import java.time.Instant;
import java.time.LocalDate;

public record Reservation(
        String reservationNumber,
        String guestName,
        String address,
        String contactNumber,
        RoomType roomType,
        LocalDate checkIn,
        LocalDate checkOut,
        int ratePerNightLkr,
        int roomQuantity,
        Instant createdAt,
        String email,
        int adults,
        int children,
        String mealPlan,
        String bookingComments,
        String internalComments,
        String paymentOption) {
}
