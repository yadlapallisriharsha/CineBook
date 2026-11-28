# Analysis - Movie Reservation System

## 1. Requirements analysis

| Requirement | Where it is handled |
|---|---|
| Sign up / log in | `AuthController`, `AuthService` (BCrypt hash, JWT) |
| Roles admin / user; seed admin; only admins promote | `Role` enum, `DataSeeder`, `PATCH /api/admin/users/{id}/promote`, rules in `SecurityConfig` |
| Admin manages movies (title, description, poster, genres) | `CatalogController` / `MovieService`, genres many-to-many |
| Movies have showtimes | `Showtime` (movie + hall + start/end + price) |
| Browse movies and showtimes for a date | `GET /api/movies?date=YYYY-MM-DD` |
| See available seats and choose | `GET /api/showtimes/{id}/seats`, React seat picker |
| Reserve seats | `POST /api/reservations` (hold) then `POST /api/reservations/{id}/pay` |
| View / cancel own upcoming reservations | `GET /api/reservations/me`, `DELETE /api/reservations/{id}` |
| Admin: all reservations, capacity, revenue | `GET /api/admin/reservations`, `/api/admin/reports/*` |

Assumptions: one currency (INR), one price per showtime, seats are individually bookable (no seat categories),
at most 10 seats per booking, 5 minute payment window, 15 minute cleaning buffer between shows.

## 2. Data model

```
users 1───* reservations *───1 showtimes *───1 movies *───* genres   (movie_genres)
                 │  1                  │
                 │                     *───1 halls 1───* seats
                 *
          reservation_seats  (reservation_id, showtime_id, seat_id)   UNIQUE(showtime_id, seat_id)
                 │
          payments 1───1 reservations
```

Key decisions
- **Hall + Seat tables** instead of a seat count: each seat has an identity, so users can pick exact seats and the
  unique constraint can work.
- **`reservation_seats` has its own `showtime_id`** (duplicated from the reservation) so the database can enforce
  `UNIQUE(showtime_id, seat_id)`. A constraint cannot span two tables, so this denormalisation is deliberate.
- **Seat rows are deleted on cancel/expiry**, while the reservation row is kept with its status for history and
  reporting. The unique index therefore only ever contains live holds and paid seats.
- **`end_time` is stored**, not computed, so the overlap check is a plain indexed range query.
- Prices are `DECIMAL(10,2)` / `BigDecimal`, never floating point.

## 3. Overbooking: the core problem

Two users click the same seat at the same moment. Naive code (check if free, then insert) has a race: both checks
pass, both inserts happen.

Options considered

| Approach | Verdict |
|---|---|
| Check then insert, no lock | Broken under concurrency |
| `synchronized` in Java | Works on one server only; fails with 2+ instances |
| Pessimistic lock (`SELECT ... FOR UPDATE`) on the showtime | Correct, but serialises all bookings of a popular show |
| Optimistic locking (`@Version`) | Needs a shared row to version; awkward for per-seat |
| **UNIQUE(showtime_id, seat_id) + one transaction** | **Chosen.** Correct on any number of servers, no lock held while the user thinks, the DB decides the winner |

Implementation (`ReservationService.create`)
1. Friendly pre-check: which of the requested seats are already taken -> `409 "Seat(s) already booked: C7"`.
2. Insert the reservation and all its seat rows in **one transaction**.
3. If two requests pass step 1 together, the second insert violates the unique index -> `DataIntegrityViolation`
   -> transaction rolls back (no partial booking) -> `409`.

Proof: `ReservationFlowTest.onlyOneUserGetsTheSameSeat` starts 10 threads booking the same seat; exactly one succeeds.

## 4. Showtime scheduling

Two time ranges overlap when `newStart < existingEnd AND newEnd > existingStart`. With
`end = start + duration + 15 min`, the same query also protects the cleaning buffer.

Race: two admins schedule overlapping shows at once; both overlap-checks pass. Fix: `HallRepository.findByIdForUpdate`
takes a row lock on the hall (`SELECT ... FOR UPDATE`) at the start of the transaction, so scheduling is serialised
per hall only. (MySQL has no exclusion constraints like PostgreSQL, hence the lock.)

Showtimes with reservations cannot be edited or deleted; the admin must cancel the reservations first.

## 5. Seat hold and payment

See `PAYMENTS.md`. State machine:

```
PENDING --pay--> CONFIRMED --cancel (upcoming only)--> CANCELLED (refund)
   |  \--release/cancel--> CANCELLED
   \--5 min timeout--> EXPIRED
```

## 6. Security analysis

- Passwords: BCrypt. Login errors are generic ("Invalid email or password") so emails can't be enumerated.
- JWT (HS256, 24 h) in the `Authorization` header; stateless. The filter reloads the user from the database on every
  request, so a promotion takes effect immediately and a deleted user stops working immediately.
- Sign-up always creates `USER`; the only ways to become admin are seed data or an existing admin.
- Authorisation is declared in `SecurityConfig` (`/api/admin/**` and all write endpoints on movies/showtimes/halls).
  Ownership rules are in the service (`cancel`, `pay` check the reservation belongs to the caller).
- Prices and totals are computed on the server from the showtime; the client only sends ids.
- Input validated with Bean Validation; errors return a uniform JSON body.
- CORS limited to configured origins. CSRF is disabled because there are no cookies/sessions.

Known gaps for production: no rate limiting / login lockout, no refresh tokens or logout-everywhere, JWT in
`localStorage` is exposed to XSS (consider httpOnly cookies), no email verification, no audit log, change the default
admin password and JWT secret.

## 7. Reporting queries

- Per showtime: `SELECT s, COUNT(rs) FROM Showtime s LEFT JOIN ReservationSeat rs ON rs.showtime = s AND
  rs.reservation.status = CONFIRMED ... GROUP BY s`. The LEFT JOIN keeps empty shows. Capacity = seats in the hall;
  occupancy = sold / capacity; revenue = sold x price.
- Per movie: `JOIN` + `GROUP BY movie` with `SUM(price)`, ordered by revenue.
- Summary: totals of the above plus counts of CONFIRMED and CANCELLED reservations in the range.
- Because cancelled/expired seat rows are deleted and only CONFIRMED counts, revenue can't be inflated by unpaid holds.

## 8. Performance and scalability

- Indexes: `(hall_id, start_time)` for the overlap/date queries, `user_id` and `showtime_id` on reservations,
  unique `(showtime_id, seat_id)` doubles as the availability lookup.
- Seat map is a single query for the hall's seats plus one for taken ids (O(seats), ~100 rows).
- Known simplifications: movie search/filter by genre is done in memory (fine for hundreds of movies; move to
  JPQL/specifications beyond that), admin reports are computed live (add caching or a summary table at scale),
  the expiry job runs on every instance (harmless because the update is idempotent; use ShedLock if it matters).
- Stateless API -> scale horizontally behind a load balancer; MySQL is the single source of truth.

## 9. Testing strategy

Implemented (`ReservationFlowTest`, H2 in MySQL mode):
concurrent booking of one seat, all-or-nothing multi-seat booking, pay then cancel frees the seat, declined payment
-> 402, overlapping showtime -> 409.
Recommended next: controller tests with `MockMvc` for 401/403 on admin routes, repository tests on real MySQL with
Testcontainers, a frontend test for the seat picker.

## 10. Risks and future work

Real payment gateway + webhooks, email confirmations/QR ticket, seat categories and dynamic pricing, waiting list for
sold-out shows, soft delete for movies, Flyway migrations, CI (GitHub Actions: `mvn test` + `npm run build`),
deployment (AWS EC2/ECS + RDS MySQL).
