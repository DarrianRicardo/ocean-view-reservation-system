# Design notes and UML

## Assumptions

- Each reservation represents one guest booking one room; guests are identified by their generated reservation number.
- The system has a fixed inventory of 12 Standard, 8 Deluxe, and 4 Suite rooms. A booking is allowed when fewer than the category inventory already overlap its dates.
- A reservation may contain more than one room, all of the same room category. Availability and charges multiply by the requested room quantity.
- Dates use ISO `YYYY-MM-DD`; check-out is exclusive and must be after check-in. The stay is limited to 365 nights.
- The sample rates are LKR 12,000, 18,000, and 25,000 per night for Standard, Deluxe, and Suite. Rates are assigned by the server, not trusted from a browser request.
- A two-step front-desk flow gathers dates and room category first, then guest contact, party size, meal preference, comments and payment collection preference.
- Meal plans and payment collection choices are stored for staff; they do not change the sample room rate or process a charge. Bills show room charges only; there are no taxes, discounts, deposits, or extra-person charges in this scenario.
- Existing reservation databases gain the guest-detail columns additively; prior bookings are retained and receive safe defaults for the new fields.
- One demo administrator is configured from environment variables. Sessions are held in memory and expire after eight hours.

## Use cases

```mermaid
flowchart LR
    Staff[Staff member]
    Login((Sign in))
    Add((Add reservation))
    Search((View reservation))
    Bill((Calculate and print bill))
    Report((View occupancy and revenue report))
    Help((Read help))
    Logout((Sign out))
    Validate((Validate guest and dates))
    Availability((Check room availability))
    Staff --> Login
    Staff --> Add
    Staff --> Search
    Staff --> Bill
    Staff --> Report
    Staff --> Help
    Staff --> Logout
    Add -. "<<include>>" .-> Validate
    Add -. "<<include>>" .-> Availability
    Bill -. "<<include>>" .-> Search
```

All reservation, billing, and report actions require authentication. Help and login are public. Failed validation or unavailable inventory prevents a reservation from being saved.

## Class diagram

```mermaid
classDiagram
    class HotelHttpServer {
      -int port
      -ReservationService reservations
      -AuthService auth
      +start() void
      -handle(HttpExchange) void
    }
    class AuthService {
      -String username
      -byte[] passwordHash
      -Map~String,Long~ sessions
      +login(String,String) String
      +isAuthenticated(String) boolean
      +logout(String) void
    }
    class ReservationService {
      -ReservationRepository repository
      +create(NewReservationRequest) Reservation
      +get(String) Reservation
      +list() List~Reservation~
      +bill(String) Bill
      +report() Map
    }
    class ReservationRepository {
      -Database database
      +create(Reservation) Reservation
      +findByNumber(String) Optional~Reservation~
      +findAll() List~Reservation~
      +countActiveOn(LocalDate) long
    }
    class Database {
      -String jdbcUrl
      +connect() Connection
      +initialize() void
    }
    class Reservation {
      +String reservationNumber
      +String guestName
      +String email
      +String address
      +String contactNumber
      +int adults
      +int children
      +String mealPlan
      +String bookingComments
      +String internalComments
      +String paymentOption
      +RoomType roomType
      +LocalDate checkIn
      +LocalDate checkOut
      +int ratePerNightLkr
    }
    class RoomType {
      <<enumeration>>
      STANDARD
      DELUXE
      SUITE
      +int nightlyRateLkr()
      +int inventory()
    }
    class Bill {
      +long nights
      +int ratePerNightLkr
      +long totalLkr
      +String currency
    }
    HotelHttpServer --> AuthService
    HotelHttpServer --> ReservationService
    ReservationService --> ReservationRepository
    ReservationRepository --> Database
    Reservation "1" --> "1" RoomType
    ReservationService ..> Bill
    ReservationRepository "1" o-- "0..*" Reservation
```

`HotelHttpServer` handles transport and status codes, the service owns validation and bill rules, and the repository owns SQL. The database relationship is composition-like: stored reservations require the database, while the repository is the only persistence boundary used by the service.

## Sequence: add a reservation

```mermaid
sequenceDiagram
    actor Staff
    participant UI as Browser UI
    participant HTTP as HotelHttpServer
    participant Service as ReservationService
    participant Repo as ReservationRepository
    participant DB as SQLite
    Staff->>UI: Choose stay dates and room category
    UI->>UI: Preview availability and room-only price
    Staff->>UI: Enter guest, contact, party, notes and collection option
    UI->>HTTP: POST /api/reservations + bearer token
    HTTP->>HTTP: Authenticate token and parse JSON
    HTTP->>Service: create(request)
    Service->>Service: Validate guest fields, dates, and room type
    Service->>Repo: create(reservation with server rate)
    Repo->>DB: Count overlapping bookings in a transaction
    alt Inventory available
        Repo->>DB: Insert reservation
        DB-->>Repo: Commit
        Repo-->>Service: Reservation
        Service-->>HTTP: Reservation
        HTTP-->>UI: 201 JSON and reservation number
    else No inventory
        Repo-->>HTTP: RoomUnavailableException
        HTTP-->>UI: 409 conflict
    end
```

Meal plans and collection choices are captured as operational booking details only. The estimated and persisted charge is the room category's nightly rate multiplied by nights stayed.

## Booking detail and billing view

Selecting a reservation retrieves its complete record and shows guest/contact details, stay dates, party size, room category, meal preference, staff notes and payment collection preference. The billing panel separates room total, taxes/extra charges, amount paid and amount due. In this coursework version, taxes/extra charges and amount paid are zero and the app does not process payments.

## Sequence: calculate a bill

```mermaid
sequenceDiagram
    actor Staff
    participant UI as Browser UI
    participant HTTP as HotelHttpServer
    participant Service as ReservationService
    participant Repo as ReservationRepository
    participant DB as SQLite
    Staff->>UI: Enter reservation number
    UI->>HTTP: GET /api/reservations/{number}/bill + bearer token
    HTTP->>Service: bill(number)
    Service->>Repo: findByNumber(number)
    Repo->>DB: SELECT reservation
    DB-->>Repo: Reservation row
    Repo-->>Service: Reservation
    Service->>Service: Nights × stored nightly rate
    Service-->>HTTP: Bill
    HTTP-->>UI: 200 JSON bill
    UI-->>Staff: Display and print bill
```

## Sequence: staff sign-in

```mermaid
sequenceDiagram
    actor Staff
    participant UI as Browser UI
    participant HTTP as HotelHttpServer
    participant Auth as AuthService
    Staff->>UI: Enter username and password
    UI->>HTTP: POST /api/auth/login
    HTTP->>Auth: login(username, password)
    Auth->>Auth: Verify PBKDF2 password hash
    alt Credentials valid
        Auth->>Auth: Create expiring bearer token
        Auth-->>HTTP: Token
        HTTP-->>UI: 200 token response
        UI-->>Staff: Show reservation desk
    else Credentials invalid
        Auth-->>HTTP: SecurityException
        HTTP-->>UI: 401 error
        UI-->>Staff: Show sign-in error
    end
```
