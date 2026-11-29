package lk.oceanview.model;

import com.fasterxml.jackson.annotation.JsonFormat;

@JsonFormat(shape = JsonFormat.Shape.OBJECT)
public enum RoomType {
    STANDARD("Standard", 12_000, 12),
    DELUXE("Deluxe", 18_000, 8),
    SUITE("Suite", 25_000, 4);

    private final String label;
    private final int nightlyRateLkr;
    private final int inventory;

    RoomType(String label, int nightlyRateLkr, int inventory) {
        this.label = label;
        this.nightlyRateLkr = nightlyRateLkr;
        this.inventory = inventory;
    }

    public String label() {
        return label;
    }

    public String getName() {
        return name();
    }

    public String getLabel() {
        return label;
    }

    public int getNightlyRateLkr() {
        return nightlyRateLkr;
    }

    public int getInventory() {
        return inventory;
    }

    public int nightlyRateLkr() {
        return nightlyRateLkr;
    }

    public int inventory() {
        return inventory;
    }
}
