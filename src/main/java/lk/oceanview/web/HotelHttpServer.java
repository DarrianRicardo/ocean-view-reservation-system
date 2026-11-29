package lk.oceanview.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import lk.oceanview.auth.AuthService;
import lk.oceanview.model.NewReservationRequest;
import lk.oceanview.model.RoomType;
import lk.oceanview.repository.ReservationRepository;
import lk.oceanview.repository.RoomUnavailableException;
import lk.oceanview.service.ReservationService;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.Executors;

public final class HotelHttpServer {
    private static final int MAX_REQUEST_BYTES = 16_384;
    private final int port;
    private final ReservationService reservations;
    private final AuthService auth;
    private final ObjectMapper json = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private HttpServer server;

    public HotelHttpServer(int port, ReservationService reservations, AuthService auth) {
        this.port = port;
        this.reservations = reservations;
        this.auth = auth;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::handle);
        server.setExecutor(Executors.newFixedThreadPool(12));
        server.start();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            if (path.equals("/") && method.equals("GET")) {
                serveIndex(exchange);
                return;
            }
            if (path.equals("/api/help") && method.equals("GET")) {
                sendJson(exchange, 200, Map.of(
                        "application", "Ocean View Resort Reservation System",
                        "instructions", "Sign in, add or search reservations, print a bill, or review the report.",
                        "roomRatesLkrPerNight", RoomType.values()));
                return;
            }
            if (path.equals("/api/auth/login") && method.equals("POST")) {
                JsonNode request = readJson(exchange);
                String token = auth.login(text(request, "username"), text(request, "password"));
                sendJson(exchange, 200, Map.of("token", token, "tokenType", "Bearer"));
                return;
            }
            if (!authenticated(exchange)) {
                return;
            }
            if (path.equals("/api/auth/logout") && method.equals("POST")) {
                auth.logout(bearerToken(exchange));
                sendJson(exchange, 200, Map.of("message", "Signed out"));
                return;
            }
            if (path.equals("/api/room-types") && method.equals("GET")) {
                sendJson(exchange, 200, RoomType.values());
                return;
            }
            if (path.equals("/api/reservations") && method.equals("GET")) {
                sendJson(exchange, 200, reservations.list());
                return;
            }
            if (path.equals("/api/reservations") && method.equals("POST")) {
                NewReservationRequest request = json.treeToValue(readJson(exchange), NewReservationRequest.class);
                sendJson(exchange, 201, reservations.create(request));
                return;
            }
            if (path.equals("/api/reports/summary") && method.equals("GET")) {
                sendJson(exchange, 200, reservations.report());
                return;
            }
            handleReservationRoute(exchange, method, path);
        } catch (SecurityException exception) {
            sendJson(exchange, 401, Map.of("error", exception.getMessage()));
        } catch (IllegalArgumentException exception) {
            sendJson(exchange, 400, Map.of("error", exception.getMessage()));
        } catch (NoSuchElementException exception) {
            sendJson(exchange, 404, Map.of("error", exception.getMessage()));
        } catch (RoomUnavailableException exception) {
            sendJson(exchange, 409, Map.of("error", exception.getMessage()));
        } catch (JsonProcessingException exception) {
            sendJson(exchange, 400, Map.of("error", "Request body must contain valid JSON"));
        } catch (SQLException exception) {
            exception.printStackTrace(System.err);
            sendJson(exchange, 500, Map.of("error", "A database error prevented the request from completing"));
        } catch (Exception exception) {
            exception.printStackTrace(System.err);
            sendJson(exchange, 500, Map.of("error", "The request could not be completed"));
        } finally {
            exchange.close();
        }
    }

    private void handleReservationRoute(HttpExchange exchange, String method, String path)
            throws SQLException, IOException {
        String prefix = "/api/reservations/";
        if (!path.startsWith(prefix)) {
            sendJson(exchange, 404, Map.of("error", "Endpoint was not found"));
            return;
        }
        String remainder = path.substring(prefix.length());
        String[] parts = remainder.split("/");
        if (parts.length == 2 && parts[1].equals("bill") && method.equals("GET")) {
            sendJson(exchange, 200, reservations.bill(parts[0]));
        } else if (parts.length == 1 && method.equals("GET")) {
            sendJson(exchange, 200, reservations.get(parts[0]));
        } else {
            sendJson(exchange, 404, Map.of("error", "Endpoint was not found"));
        }
    }

    private boolean authenticated(HttpExchange exchange) throws IOException {
        if (auth.isAuthenticated(bearerToken(exchange))) {
            return true;
        }
        sendJson(exchange, 401, Map.of("error", "Sign in to access this resource"));
        return false;
    }

    private static String bearerToken(HttpExchange exchange) {
        String authorization = exchange.getRequestHeaders().getFirst("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        return authorization.substring("Bearer ".length()).trim();
    }

    private JsonNode readJson(HttpExchange exchange) throws IOException {
        try (InputStream input = exchange.getRequestBody()) {
            byte[] body = input.readNBytes(MAX_REQUEST_BYTES + 1);
            if (body.length > MAX_REQUEST_BYTES) {
                throw new IllegalArgumentException("Request body is too large");
            }
            if (body.length == 0) {
                throw new IllegalArgumentException("A JSON request body is required");
            }
            return json.readTree(body);
        }
    }

    private static String text(JsonNode node, String field) {
        if (node == null || !node.hasNonNull(field) || !node.get(field).isTextual()) {
            return null;
        }
        return node.get(field).asText();
    }

    private void serveIndex(HttpExchange exchange) throws IOException {
        try (InputStream input = HotelHttpServer.class.getResourceAsStream("/static/index.html")) {
            if (input == null) {
                sendJson(exchange, 500, Map.of("error", "Application interface is unavailable"));
                return;
            }
            byte[] body = input.readAllBytes();
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = json.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
