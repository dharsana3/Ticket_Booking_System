# SeatHold — Ticket Booking System

A full-stack, high-concurrency seat-hold and ticket-booking platform built with
**Java 17 / Spring Boot 3**, **React 18 / Vite**, and **MySQL 8** (or H2 for
local development). The project simulates a real-world movie / concert /
flight booking flow where many users attempt to reserve the same seats at the
same time, and was built primarily as a deep-dive into concurrency, transactions,
locking, scheduling, real-time updates, and scalable backend design.

---

## Architecture at a glance

```
┌─────────────┐   REST + STOMP/WebSocket   ┌──────────────────────────┐   JDBC   ┌──────────┐
│  React app  │  ◀─────────────────────▶   │   Spring Boot backend    │ ◀──────▶ │  MySQL   │
│ (Vite, JWT) │                            │  (controller/service/    │          │ (InnoDB) │
└─────────────┘                            │   repo + schedulers)     │          └──────────┘
                                           └──────────────────────────┘
```

### Repository layout

```
.
├── backend/                Spring Boot 3 / Maven project (Java 17)
│   ├── src/main/java/com/booking/
│   │   ├── bootstrap/      DataSeeder (admin + demo events)
│   │   ├── config/         Async, Security, WebSocket, Properties
│   │   ├── controller/     REST controllers
│   │   ├── dto/            Request / response DTOs (Bean Validation)
│   │   ├── exception/      Domain exceptions + GlobalExceptionHandler
│   │   ├── model/          JPA entities + enums
│   │   ├── repository/     Spring Data JPA repos w/ pessimistic locks
│   │   ├── scheduler/      Hold expiration + event-status jobs
│   │   ├── security/       JWT filter, user-details, principal
│   │   └── service/        AuthService, EventService, SeatService, BookingService
│   └── src/main/resources/application.yml
├── frontend/               React 18 + Vite SPA
│   └── src/
│       ├── api/            axios client + endpoints
│       ├── components/     Layout, SeatMap, ProtectedRoute
│       ├── context/        AuthContext, ToastContext
│       ├── hooks/          useSeatStream (STOMP), useCountdown
│       └── pages/          Login, Register, Events, Booking, …
├── database/schema.sql     Standalone MySQL DDL (matches JPA model)
└── README.md
```

---

## Concurrency model

Booking is the hot path of this system; getting it right is the whole point of
the project. The design defends against double-booking on three independent
layers:

1. **In-JVM per-event fair `ReentrantLock`**
   `BookingService.eventLocks: ConcurrentHashMap<Long, ReentrantLock>`. A
   booking attempt acquires the lock for its event first (with a 2-second
   timeout). This drastically reduces DB contention on hot events while
   leaving cold events fully parallel.

2. **Pessimistic row locks** (`PESSIMISTIC_WRITE` with `lock.timeout`)
   Seats are loaded via `SeatRepository.findSeatsForUpdate(...)` — a
   `SELECT … FOR UPDATE` issued in **deterministic seat-id order** so
   no two transactions can ever deadlock on the same pair of seats.

3. **Conditional UPDATE guard**
   After the lock, we run
   ```sql
   UPDATE seats SET status = 'HELD'
    WHERE id IN (...) AND status = 'AVAILABLE'
   ```
   and require the row-count to equal the requested count. Even if the
   lock contract is somehow violated, this guarantees no stale claim slips
   through.

4. **Optimistic locking via `@Version`** on `Event`, `Seat`, `Booking`
   Detects concurrent admin edits and concurrent `availableSeats` updates;
   Hibernate surfaces this as `OptimisticLockingFailureException` →
   handled in `GlobalExceptionHandler` → 409 to the client.

5. **`READ_COMMITTED` isolation**
   Pessimistic row locks already serialize the critical section per seat, so
   higher isolation levels would just add overhead.

The verified property: out of 20 simultaneous threads requesting the same two
seats, exactly **1 succeeds and 19 cleanly fail** (see
`backend/src/test/java/com/booking/BookingConcurrencyTest.java`).

### Booking lifecycle

```
            ┌────────────┐  hold()  ┌────────┐  confirm()  ┌──────────┐
AVAILABLE ──┤   user     ├─────────▶│  HELD  ├────────────▶│  BOOKED  │
            └────────────┘          └────────┘             └──────────┘
                                       │     ▲
                          timeout/cancel │     │   payment failed / cancel
                                       ▼     │
                                    EXPIRED / AVAILABLE
```

### Background jobs

| Job                        | File                                  | Frequency        |
|----------------------------|---------------------------------------|------------------|
| Release expired holds      | `HoldExpirationScheduler`             | every 30 s       |
| Sync event status / counts | `EventStatusScheduler`                | every 60 s       |

Both run on a dedicated `taskScheduler` pool (`AsyncConfig`) so jobs are not
serialized. Each expired hold is released in its own `REQUIRES_NEW` transaction
so a single bad row never aborts the batch.

### Real-time updates

The backend publishes seat-status changes via STOMP-over-WebSocket on
`/topic/events/{eventId}/seats` **only after the transaction commits**
(`TransactionSynchronization.afterCommit`). The frontend
(`useSeatStream` hook) subscribes per event and patches its in-memory seat map
on every push. The booking page additionally drops any of its own selected
seats that were just taken by another user.

---

## Tech stack

**Backend**

- Spring Boot 3.3.4, Java 17
- Spring Web · Data JPA · Security · Validation · WebSocket
- jjwt 0.12 for JWT
- HikariCP, Hibernate 6, Lombok
- MySQL 8 (production); H2 in-memory (tests & dev)

**Frontend**

- React 18, React Router 6, Vite 5
- axios for REST
- `@stomp/stompjs` + `sockjs-client` for live updates

**Infra**

- The two `@Scheduled` jobs and `taskExecutor`/`taskScheduler` pools live in
  `AsyncConfig.java`.

---

## Getting started

### 1 · Prerequisites

- **JDK 17** (any vendor)
- **Maven 3.9+**
- **Node 18+** and **npm**
- **MySQL 8** (optional — H2 profile works out of the box)

### 2 · Run the backend

```bash
cd backend

# Option A: MySQL (recommended for the real concurrency story)
export DB_URL='jdbc:mysql://localhost:3306/ticket_booking?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true'
export DB_USERNAME=root
export DB_PASSWORD=root
mvn spring-boot:run

# Option B: in-memory H2 (no setup; great for the first run)
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

The API will be available at `http://localhost:8080/api`.

On Windows PowerShell:

```powershell
$env:DB_URL  = 'jdbc:mysql://localhost:3306/ticket_booking?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true'
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = 'root'
mvn spring-boot:run
```

### 3 · Run the frontend

```bash
cd frontend
npm install      # one-time
npm run dev
```

Open <http://localhost:5173>. Vite proxies `/api` and `/ws` to the backend.

### 4 · Seeded accounts

`DataSeeder` creates these on first start (when `users` is empty):

| Username | Password   | Roles        |
|----------|------------|--------------|
| admin    | admin123   | ADMIN, USER  |
| demo     | demo1234   | USER         |

Two demo events (a movie and a concert) are seeded with VIP + standard rows.

---

## API surface

All endpoints are mounted under `/api`. Public endpoints don't require auth;
everything else expects `Authorization: Bearer <jwt>`.

| Method  | Path                              | Auth          | Purpose                       |
|---------|-----------------------------------|---------------|-------------------------------|
| `POST`  | `/auth/register`                  | public        | Create account, returns JWT   |
| `POST`  | `/auth/login`                     | public        | Login, returns JWT            |
| `GET`   | `/events`                         | public        | List events (filter/page)     |
| `GET`   | `/events/upcoming`                | public        | List upcoming events          |
| `GET`   | `/events/{id}`                    | public        | Event detail                  |
| `GET`   | `/seats/events/{eventId}`         | public        | Full seat map for an event    |
| `POST`  | `/bookings/hold`                  | USER          | Place a temporary hold        |
| `POST`  | `/bookings/confirm`               | USER          | Pay + finalize a hold         |
| `DELETE`| `/bookings/hold/{holdToken}`      | USER          | Release a hold                |
| `GET`   | `/bookings/me`                    | USER          | My booking history            |
| `GET`   | `/bookings/{reference}`           | USER (owner)  | Booking detail                |
| `POST`  | `/admin/events`                   | ADMIN         | Create event + seat layout    |
| `PUT`   | `/admin/events/{id}`              | ADMIN         | Update event                  |
| `POST`  | `/admin/events/{id}/cancel`       | ADMIN         | Cancel event                  |
| `DELETE`| `/admin/events/{id}`              | ADMIN         | Delete event                  |
| `WS`    | `/ws` → `/topic/events/{id}/seats`| public        | Live seat-status updates      |

Error responses use a consistent JSON shape:

```json
{
  "timestamp": "2026-05-11T12:00:00Z",
  "status": 409,
  "error": "Conflict",
  "errorCode": "SEAT_UNAVAILABLE",
  "message": "Seat A1 is currently HELD",
  "path": "/api/bookings/hold"
}
```

---

## Running tests

```bash
cd backend
mvn test                                              # all tests
mvn test "-Dtest=BookingConcurrencyTest"              # concurrency only
```

`BookingConcurrencyTest` fires 20 parallel threads at the same two seats and
asserts exactly one wins.

---

## Production database (MySQL)

The schema is created/maintained automatically by Hibernate
(`ddl-auto: update`). For deterministic production deploys, set
`ddl-auto: validate` and apply `database/schema.sql` (or migrate via Flyway).
Notable bits:

- All FKs and indexes are defined on the entities and mirrored in `schema.sql`.
- `seat_hold_seats` has a `UNIQUE(seat_id)` constraint — a seat cannot be in
  two active holds simultaneously.
- `bookings.booking_reference` and `payments.transaction_id` are unique.
- Recommended MySQL settings:
  - `innodb_lock_wait_timeout = 5` (fail fast, surface as 409)
  - `transaction_isolation = READ-COMMITTED`

---

## Configuration

All knobs live in `backend/src/main/resources/application.yml` and can be
overridden by env vars:

| Env var                  | Default                              | Purpose                          |
|--------------------------|--------------------------------------|----------------------------------|
| `DB_URL`                 | `jdbc:mysql://localhost:3306/...`    | JDBC URL                         |
| `DB_USERNAME`/`PASSWORD` | `root` / `root`                      | DB credentials                   |
| `JWT_SECRET`             | _(demo value)_                       | Replace in production!           |
| `CORS_ORIGINS`           | `http://localhost:5173,...`          | Comma-separated allowed origins  |
| `app.booking.hold-duration-seconds`    | `300` (5 min)              | How long a hold stays valid      |
| `app.booking.cleanup-interval-ms`      | `30000`                    | Hold-cleanup tick                |
| `app.booking.max-seats-per-booking`    | `10`                       | Per-request seat cap             |

---

## What this project demonstrates

| Requirement                                      | Where it lives                                    |
|--------------------------------------------------|---------------------------------------------------|
| Layered architecture (controller/service/repo)   | `controller/`, `service/`, `repository/`          |
| Bean Validation + DTOs                           | `dto/**` + `@Valid` in controllers                |
| Global exception handling                        | `GlobalExceptionHandler`                          |
| JWT auth, USER & ADMIN roles                     | `security/`, `SecurityConfig`                     |
| Pessimistic locking (`SELECT … FOR UPDATE`)       | `SeatRepository.findSeatsForUpdate`               |
| Optimistic locking (`@Version`)                   | `Event`, `Seat`, `Booking`                        |
| Custom isolation level                           | `holdTxTemplate` in `BookingService`              |
| Multithreading + concurrent collections          | `eventLocks` `ConcurrentHashMap`, `ReentrantLock` |
| `@Scheduled` cleanup                             | `HoldExpirationScheduler`, `EventStatusScheduler` |
| `@Async` + dedicated thread pools                | `AsyncConfig`, `RealtimeNotifier`                 |
| Transactional after-commit hooks                 | `BookingService.registerAfterCommit`              |
| WebSocket real-time updates                      | `WebSocketConfig`, `RealtimeNotifier`, `useSeatStream` |
| Frontend countdown timer                         | `useCountdown` + `BookingPage`                    |
| Admin event management                           | `AdminController` + `AdminEventsPage`             |
| Booking history dashboard                        | `MyBookingsPage`                                  |

---

## Roadmap (the optional/stretch items)

- Redis-backed `SeatHold` for cross-node sharing
- Real payment gateway integration (Stripe sandbox)
- Waitlist & auto-promote on hold expiry
- Booking analytics dashboard for admins
- QR-code ticket generation
- Email/SMS notifications via async event bus
