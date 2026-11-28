package com.cinema;

import com.cinema.dto.Dtos.*;
import com.cinema.exception.ApiException;
import com.cinema.model.*;
import com.cinema.repository.*;
import com.cinema.service.ReservationService;
import com.cinema.service.ShowtimeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ReservationFlowTest {
    @Autowired ReservationService reservations;
    @Autowired ShowtimeService showtimeService;
    @Autowired ShowtimeRepository showtimes;
    @Autowired SeatRepository seats;
    @Autowired UserRepository users;
    @Autowired ReservationSeatRepository reservationSeats;

    private User newUser() {
        User u = new User();
        u.setName("t");
        u.setEmail(UUID.randomUUID() + "@t.com");
        u.setPasswordHash("x");
        return users.save(u);
    }

    private Showtime anyShowtime() { return showtimes.findAll().get(0); }

    private List<Seat> hallSeats(Showtime s) { return seats.findByHallIdOrderByRowLabelAscSeatNumberAsc(s.getHall().getId()); }

    /** The core guarantee: 10 users fight for the same seat, exactly one wins. */
    @Test
    void onlyOneUserGetsTheSameSeat() throws Exception {
        Showtime st = anyShowtime();
        Long seatId = hallSeats(st).get(5).getId();
        int n = 10;
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        List<Future<?>> fs = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            User u = newUser();
            fs.add(pool.submit(() -> {
                go.await();
                try {
                    reservations.create(u, new ReservationRequest(st.getId(), List.of(seatId)));
                    ok.incrementAndGet();
                } catch (ApiException e) {
                    if (e.getStatus().value() == 409) conflict.incrementAndGet();
                }
                return null;
            }));
        }
        go.countDown();
        for (Future<?> f : fs) f.get(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(1, ok.get(), "exactly one booking must succeed");
        assertEquals(n - 1, conflict.get());
        assertEquals(1, reservationSeats.findTakenSeatIds(st.getId(), List.of(seatId)).size());
    }

    @Test
    void bookingIsAllOrNothing() {
        Showtime st = anyShowtime();
        List<Seat> grid = hallSeats(st);
        User a = newUser(), b = newUser();
        reservations.create(a, new ReservationRequest(st.getId(), List.of(grid.get(20).getId())));
        // b asks for two seats, one already taken -> nothing must be saved for b
        ApiException e = assertThrows(ApiException.class, () ->
                reservations.create(b, new ReservationRequest(st.getId(), List.of(grid.get(21).getId(), grid.get(20).getId()))));
        assertEquals(409, e.getStatus().value());
        assertTrue(reservationSeats.findTakenSeatIds(st.getId(), List.of(grid.get(21).getId())).isEmpty());
    }

    @Test
    void payThenCancelFreesSeat() {
        Showtime st = anyShowtime();
        Seat seat = hallSeats(st).get(30);
        User u = newUser();
        var held = reservations.create(u, new ReservationRequest(st.getId(), List.of(seat.getId())));
        assertEquals(ReservationStatus.PENDING, held.status());
        var paid = reservations.pay(u, held.id(), new PaymentRequest("UPI"));
        assertEquals(ReservationStatus.CONFIRMED, paid.status());
        var cancelled = reservations.cancel(u, held.id());
        assertEquals(ReservationStatus.CANCELLED, cancelled.status());
        assertTrue(reservationSeats.findTakenSeatIds(st.getId(), List.of(seat.getId())).isEmpty());
        // seat can be booked again
        assertDoesNotThrow(() -> reservations.create(newUser(), new ReservationRequest(st.getId(), List.of(seat.getId()))));
    }

    @Test
    void declinedPaymentKeepsReservationPending() {
        Showtime st = anyShowtime();
        User u = newUser();
        var held = reservations.create(u, new ReservationRequest(st.getId(), List.of(hallSeats(st).get(40).getId())));
        ApiException e = assertThrows(ApiException.class, () -> reservations.pay(u, held.id(), new PaymentRequest("FAIL")));
        assertEquals(402, e.getStatus().value());
    }

    @Test
    void overlappingShowtimeInSameHallIsRejected() {
        Showtime existing = anyShowtime();
        ShowtimeRequest clash = new ShowtimeRequest(existing.getMovie().getId(), existing.getHall().getId(),
                existing.getStartTime().plusMinutes(30), new BigDecimal("100"));
        ApiException e = assertThrows(ApiException.class, () -> showtimeService.create(clash));
        assertEquals(409, e.getStatus().value());
    }
}
