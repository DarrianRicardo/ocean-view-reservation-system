# Test plan

## Objective

Check that staff access is controlled, invalid reservation data is rejected, room availability is respected, and the amount billed matches the number of nights and the server's room rate.

## Automated test data and expected results

| Case | Input | Expected result |
|---|---|---|
| Valid login | Configured username and password | A token is returned and is accepted |
| Invalid login | Wrong password or username | Authentication fails |
| Logout | A valid token | Token is rejected after logout |
| Valid booking and bill | Standard, 2026-12-01 to 2026-12-04 | Three nights at LKR 12,000; total LKR 36,000 |
| Same-day checkout | Check-in and check-out both 2026-12-04 | Validation error; no row is created |
| Malformed date | `not-a-date` | Validation error |
| Inventory limit | Thirteen overlapping Standard bookings | First twelve succeed; the thirteenth is rejected |
| Non-overlapping dates | A room type is booked for adjacent stays | Adjacent bookings remain valid because checkout is exclusive |
| Guest details | Booking with email, party size, notes, meal plan and collection option | Details persist and are returned by reservation lookup |
| Invalid guest data | Malformed email or zero adults | Validation error; no row is created |
| Existing database migration | Open a database created before guest-detail fields existed | Existing booking remains and new fields receive safe defaults |
| Multi-room reservation | Request two rooms with sufficient capacity | Two rooms are reserved and the bill multiplies by quantity |
| Multi-room capacity | Request more rooms than remain for overlapping dates | Booking is rejected with a conflict |

The corresponding automated cases are in `src/test/java/lk/oceanview`. Run them with `mvn test`. SQLite integration tests use a fresh temporary database per test, so they do not alter the developer's local `hotel.db`.

## TDD workflow

For each business rule, write a failing test first (date validation, calculated total, or inventory capacity), implement the smallest service/repository change that makes it pass, and rerun the affected test. Then run the complete suite before packaging. The tests focus on observable outcomes rather than internal method calls. Manual acceptance checks should additionally cover sign-in in a browser, creating and searching for a booking, printing a bill, and confirming a booking survives application restart.

## Coverage limits

The automated suite does not yet test HTTP routing, concurrent writers from multiple application processes, browser accessibility, or production hosting. Those require additional integration and deployment tests. The fixed rates and capacity are coursework assumptions and should be confirmed with resort management before real use.
