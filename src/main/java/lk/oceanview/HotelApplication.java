package lk.oceanview;

import lk.oceanview.auth.AuthService;
import lk.oceanview.db.Database;
import lk.oceanview.repository.ReservationRepository;
import lk.oceanview.service.ReservationService;
import lk.oceanview.web.HotelHttpServer;

import java.io.IOException;
import java.sql.SQLException;

public final class HotelApplication {
    private HotelApplication() {
    }

    public static void main(String[] args) throws SQLException, IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        String databasePath = System.getenv().getOrDefault("HOTEL_DB_PATH", "hotel.db");
        String username = System.getenv().getOrDefault("HOTEL_ADMIN_USERNAME", "admin");
        String password = System.getenv().getOrDefault("HOTEL_ADMIN_PASSWORD", "admin123");

        Database database = new Database(databasePath);
        database.initialize();
        ReservationService reservations = new ReservationService(new ReservationRepository(database));
        HotelHttpServer server = new HotelHttpServer(port, reservations, new AuthService(username, password));
        server.start();
        System.out.printf("Ocean View reservation system listening at http://localhost:%d%n", port);
        System.out.println("Set HOTEL_ADMIN_USERNAME and HOTEL_ADMIN_PASSWORD before non-demo use.");
    }
}
