package lk.oceanview.model;

public record Bill(
        String reservationNumber,
        String guestName,
        String roomType,
        String checkIn,
        String checkOut,
        long nights,
        int roomQuantity,
        int ratePerNightLkr,
        long totalLkr,
        String currency) {
}
