package lk.oceanview.model;

public record NewReservationRequest(
        String guestName,
        String address,
        String contactNumber,
        String roomType,
        String checkIn,
        String checkOut,
        String email,
        Integer adults,
        Integer children,
        String mealPlan,
        String bookingComments,
        String internalComments,
        String paymentOption,
        Integer roomQuantity) {

    public NewReservationRequest(String guestName, String address, String contactNumber,
                                 String roomType, String checkIn, String checkOut) {
        this(guestName, address, contactNumber, roomType, checkIn, checkOut,
                "guest@example.test", 2, 0, "ROOM_ONLY", "", "", "HOTEL_COLLECT", 1);
    }

    public NewReservationRequest(String guestName, String address, String contactNumber,
                                 String roomType, String checkIn, String checkOut,
                                 String email, Integer adults, Integer children, String mealPlan,
                                 String bookingComments, String internalComments, String paymentOption) {
        this(guestName, address, contactNumber, roomType, checkIn, checkOut, email, adults, children,
                mealPlan, bookingComments, internalComments, paymentOption, 1);
    }
}
