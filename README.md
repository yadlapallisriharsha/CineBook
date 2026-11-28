# 🎬 CineBook - Movie Reservation System

Full-stack movie ticket booking: **Java 17 + Spring Boot 3**, **MySQL 8**, **React (Vite)**, **Docker**.

Users sign up, browse movies by date, pick exact seats, pay, and manage bookings. Admins manage movies,
halls and showtimes, promote users, and see reservations, capacity, occupancy and revenue.

## Run with Docker (easiest)

```bash
cp .env.example .env        # optional: change passwords/secrets
docker compose up --build
```

| What | URL |
|---|---|
| Website | http://localhost:3000 |
| API | http://localhost:8080 |
| Swagger UI (API docs) | http://localhost:8080/swagger-ui.html |

Seeded admin: `admin@cinema.com` / `Admin@123` (change via `.env`). Demo movies, two halls and showtimes for the
next 3 days are created on first start (`SEED_DEMO=false` to disable).

## Run without Docker (development)

```bash
# 1. MySQL
docker run -d --name cinema-mysql -e MYSQL_ROOT_PASSWORD=root -p 3306:3306 mysql:8.4

# 2. Backend (needs JDK 17 + Maven)
cd backend && mvn spring-boot:run          # http://localhost:8080

# 3. Frontend (needs Node 20+)
cd frontend && npm install && npm run dev  # http://localhost:5173 (proxies /api to :8080)
```

Tests (use in-memory H2, no MySQL needed): `cd backend && mvn test`

## File structure

```
movie-reservation/
├── docker-compose.yml          MySQL + backend + frontend
├── .env.example                copy to .env (never commit .env)
├── .gitignore
├── .github/workflows/ci.yml    GitHub Actions: backend tests + frontend build
├── docs/
│   ├── ANALYSIS.md             requirements, data model, concurrency, security analysis
│   ├── PAYMENTS.md             how payments work + real gateway guide
│   └── schema.sql              reference MySQL schema
├── backend/
│   ├── Dockerfile  pom.xml
│   └── src/
│       ├── main/java/com/cinema/
│       │   ├── MovieReservationApplication.java
│       │   ├── config/       SecurityConfig, DataSeeder
│       │   ├── security/     JwtService, JwtAuthFilter
│       │   ├── controller/   Auth, Catalog (movies/genres/halls/showtimes), Reservation, Admin
│       │   ├── service/      Auth, Movie, Genre, Hall, Showtime, Reservation, Report,
│       │   │                 PaymentGateway + MockPaymentGateway, ReservationExpiryJob
│       │   ├── repository/   Spring Data JPA repositories + custom queries
│       │   ├── model/        JPA entities (User, Movie, Genre, Hall, Seat, Showtime,
│       │   │                 Reservation, ReservationSeat, Payment) + enums
│       │   ├── dto/          Dtos.java (all request/response records)
│       │   └── exception/    ApiException, GlobalExceptionHandler
│       ├── main/resources/application.properties
│       └── test/             ReservationFlowTest (concurrency, payment, overlap)
└── frontend/
    ├── Dockerfile  nginx.conf  package.json  vite.config.js  index.html
    └── src/
        ├── main.jsx  App.jsx  api.js  auth.jsx  styles.css
        ├── pages/   Movies, SeatPage, PayBox, MyBookings, Login
        └── admin/   Admin (tabs), AdminMovies, AdminShowtimes, AdminReservations,
                     AdminReports, AdminUsers
```

## API overview

| Method & path | Who | Purpose |
|---|---|---|
| `POST /api/auth/signup`, `/login`, `GET /api/auth/me` | public / user | account + JWT |
| `GET /api/movies?date=&genreId=&q=` | public | movies with showtimes for a date |
| `GET /api/showtimes/{id}/seats` | public | seat map (available / taken) |
| `POST /api/reservations` | user | hold seats (PENDING, 5 min) |
| `POST /api/reservations/{id}/pay` | user | pay -> CONFIRMED |
| `GET /api/reservations/me`, `DELETE /api/reservations/{id}` | user | my bookings, cancel upcoming |
| `POST/PUT/DELETE /api/movies`, `POST /api/genres`, `POST /api/halls`, `POST/PUT/DELETE /api/showtimes` | admin | management |
| `GET /api/admin/reservations`, `/reports/summary`, `/reports/showtimes`, `/reports/movies` | admin | reporting |
| `GET /api/admin/users`, `PATCH /api/admin/users/{id}/promote` | admin | roles |

## How the hard parts work

- **No overbooking:** `UNIQUE(showtime_id, seat_id)` on `reservation_seats` + one transaction per booking. See `docs/ANALYSIS.md`.
- **No overlapping showtimes:** interval check `newStart < existingEnd AND newEnd > existingStart` under a row lock on the hall.
- **Payments:** hold -> pay -> confirm, with a mock gateway behind an interface. See `docs/PAYMENTS.md`.

## Push to GitHub

```bash
cd movie-reservation
git init
git add .
git status                      # check that .env is NOT listed
git commit -m "Initial commit: movie reservation system"
git branch -M main
# create an empty repo on github.com first (no README), then:
git remote add origin https://github.com/<your-username>/movie-reservation.git
git push -u origin main
```
