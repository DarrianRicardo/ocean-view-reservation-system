# Ocean View Resort Reservation System

A Java 17+ reservation application built for the CIS6003 assessment scenario. It uses a small REST web service, a browser interface, and a persistent SQLite database. It does **not** use Spring Boot.

## Run

Install Java 17 or newer and Maven 3.9+, then:

```sh
mvn test
mvn package
java -jar target/ocean-view-reservations-1.0.0-jar-with-dependencies.jar
```

Open [http://localhost:8080](http://localhost:8080). The demo account is `admin` / `admin123`. For any shared or deployed instance, set `HOTEL_ADMIN_USERNAME` and `HOTEL_ADMIN_PASSWORD` to private values before starting the service. Optional settings: `PORT` (default `8080`) and `HOTEL_DB_PATH` (default `hotel.db`).

SQLite creates the database and tables on first start. Keep the database file in a protected, backed-up location. Do not expose the demo configuration or an unencrypted HTTP connection to the public internet.

## Features

- Staff sign-in with expiring bearer sessions and PBKDF2-HMAC-SHA256 password verification.
- Guest reservation create, list, and lookup, with input checks and unique reservation numbers.
- Two-step booking flow with dates, room availability and quantity, guest contact, party size, meal preference, comments, and collection option.
- Room inventory and date-overlap checks to prevent overbooking.
- Printable bill based on nights stayed and the room's server-side nightly rate.
- Summary report showing booking count, occupied rooms today, and total booked revenue.
- Help endpoint and a responsive, same-origin browser interface.

Room rates and inventory are configurable in `RoomType.java`: Standard (LKR 12,000/night, 12 rooms), Deluxe (LKR 18,000/night, 8 rooms), and Suite (LKR 25,000/night, 4 rooms). A reservation can book multiple rooms of one category; those rooms count individually against availability and the bill is `nights × rooms × nightly rate`. The example assumes a single resort-wide inventory and no taxes or extra charges; a checkout date is not charged as an overnight stay. Meal plans and payment collection choices are staff notes only; they do not adjust the room rate or process a charge. Existing SQLite databases are upgraded in place with default values for added reservation fields.

## REST API

All responses use JSON. Except for login and help, endpoints require `Authorization: Bearer <token>`.

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/auth/login` | Sign in with `{"username":"...","password":"..."}` |
| `POST` | `/api/auth/logout` | Revoke the current session |
| `GET` | `/api/help` | Public usage guidance and room rates |
| `GET` | `/api/room-types` | Room names, rates, and inventory |
| `POST` | `/api/reservations` | Create a reservation |
| `GET` | `/api/reservations` | List reservations |
| `GET` | `/api/reservations/{number}` | Retrieve reservation details |
| `GET` | `/api/reservations/{number}/bill` | Calculate the stay bill |
| `GET` | `/api/reports/summary` | Retrieve the summary report |

Creation body example:

```json
{
  "guestName": "Ada Guest",
  "email": "ada@example.com",
  "address": "1 Ocean Road, Galle",
  "contactNumber": "+94 77 123 4567",
  "roomType": "STANDARD",
  "checkIn": "2026-12-01",
  "checkOut": "2026-12-04",
  "adults": 2,
  "children": 0,
  "roomQuantity": 1,
  "mealPlan": "ROOM_ONLY",
  "bookingComments": "",
  "internalComments": "",
  "paymentOption": "HOTEL_COLLECT"
}
```

## Structure and design

- `web/HotelHttpServer`: JDK `HttpServer` adapter that routes requests and maps errors to HTTP status codes.
- `service/ReservationService`: validates reservation input and contains booking/billing rules.
- `repository/ReservationRepository`: JDBC persistence and transaction-scoped inventory checks.
- `db/Database`: SQLite schema initialization and connections.
- `auth/AuthService`: authentication and expiring in-memory sessions.
- `model`: typed request, reservation, room-rate, and bill objects.

The repository and service layers separate persistence from business rules (Repository and Service Layer patterns). `RoomType` owns each room category's rate and inventory, centralizing the pricing/capacity policy. The complete use-case, class, and sequence diagrams and assumptions are in [`docs/design.md`](docs/design.md). The validation and test approach is documented in [`docs/test-plan.md`](docs/test-plan.md).

## Tests and limitations

`mvn test` runs automated tests for login/session revocation, validation, bill calculations, and overlapping room capacity. This is a coursework/demo baseline: production deployments should add a managed staff-user store and password changes, HTTPS termination, backups, audit logs, CSRF protections if cookie auth is introduced, and operational monitoring.

The GitHub Actions workflow in `.github/workflows/ci.yml` runs the test suite and packages the runnable JAR on pushes and pull requests. Publishing this project to a public GitHub repository still requires the student's own repository and account.
