package lk.oceanview.repository;

public final class RoomUnavailableException extends RuntimeException {
    public RoomUnavailableException() {
        super("No rooms of this type are available for the selected dates");
    }
}
