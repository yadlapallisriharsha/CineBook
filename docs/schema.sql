-- Reference schema (MySQL 8). The app creates these tables itself via Hibernate (ddl-auto=update).
-- For production, move this into Flyway migrations and set ddl-auto=validate.

CREATE TABLE users (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  name          VARCHAR(100) NOT NULL,
  email         VARCHAR(150) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role          VARCHAR(10)  NOT NULL,                 -- USER | ADMIN
  created_at    DATETIME(6)  NOT NULL
);

CREATE TABLE genres (
  id   BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(60) NOT NULL UNIQUE
);

CREATE TABLE movies (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  title            VARCHAR(200) NOT NULL,
  description      TEXT,
  poster_url       VARCHAR(500),
  duration_minutes INT NOT NULL
);

CREATE TABLE movie_genres (
  movie_id BIGINT NOT NULL REFERENCES movies(id),
  genre_id BIGINT NOT NULL REFERENCES genres(id),
  PRIMARY KEY (movie_id, genre_id)
);

CREATE TABLE halls (
  id   BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(60) NOT NULL UNIQUE
);

CREATE TABLE seats (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  hall_id     BIGINT NOT NULL REFERENCES halls(id),
  row_label   VARCHAR(3) NOT NULL,
  seat_number INT NOT NULL,
  CONSTRAINT uq_seat_position UNIQUE (hall_id, row_label, seat_number)
);

CREATE TABLE showtimes (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  movie_id   BIGINT NOT NULL REFERENCES movies(id),
  hall_id    BIGINT NOT NULL REFERENCES halls(id),
  start_time DATETIME(6) NOT NULL,
  end_time   DATETIME(6) NOT NULL,                     -- start + duration + 15 min buffer
  price      DECIMAL(10,2) NOT NULL,
  INDEX idx_showtime_hall_start (hall_id, start_time)
);

CREATE TABLE reservations (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT NOT NULL REFERENCES users(id),
  showtime_id BIGINT NOT NULL REFERENCES showtimes(id),
  status      VARCHAR(12) NOT NULL,                    -- PENDING | CONFIRMED | CANCELLED | EXPIRED
  total_price DECIMAL(10,2) NOT NULL,
  created_at  DATETIME(6) NOT NULL,
  expires_at  DATETIME(6),                             -- seat-hold deadline while PENDING
  cancelled_at DATETIME(6),
  INDEX idx_res_user (user_id),
  INDEX idx_res_showtime (showtime_id)
);

-- One row per held/booked seat. Deleted on cancel/expiry, which frees the seat.
CREATE TABLE reservation_seats (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  reservation_id BIGINT NOT NULL REFERENCES reservations(id),
  showtime_id    BIGINT NOT NULL REFERENCES showtimes(id),
  seat_id        BIGINT NOT NULL REFERENCES seats(id),
  CONSTRAINT uq_showtime_seat UNIQUE (showtime_id, seat_id)   -- <- makes double booking impossible
);

CREATE TABLE payments (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  reservation_id BIGINT NOT NULL UNIQUE REFERENCES reservations(id),
  amount         DECIMAL(10,2) NOT NULL,
  status         VARCHAR(10) NOT NULL,                 -- SUCCESS | REFUNDED
  method         VARCHAR(20) NOT NULL,
  provider_ref   VARCHAR(100) NOT NULL,
  created_at     DATETIME(6) NOT NULL
);
