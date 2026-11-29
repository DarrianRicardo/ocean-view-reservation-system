package lk.oceanview.model;

public record NewReservationRequest(
        String guestName,
        String address,
        String contactNumber,
        String roomType,
        String checkIn,
        String checkOut) {
}
