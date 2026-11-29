package com.cinema.service;

import com.cinema.dto.Dtos.*;
import com.cinema.exception.ApiException;
import com.cinema.model.*;
import com.cinema.repository.*;
import com.cinema.service.NotificationService.BookingEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReservationService {
    /** How long selected seats stay held while the user pays. */
    public static final int HOLD_MINUTES = 5;

    private final ReservationRepository reservations;
    private final ReservationSeatRepository reservationSeats;
    private final ShowtimeRepository showtimes;
    private final SeatRepository seats;
    private final UserRepository users;
    private final PaymentRepository payments;
    private final PaymentGateway gateway;
    private final org.springframework.context.ApplicationEventPublisher events;

    /**
     * Step 1 - hold the seats (status PENDING, expires in HOLD_MINUTES). All seats or none.
     * Overbooking defence:
     *   1. friendly pre-check of already-taken seats (fast 409 with the seat names)
     *   2. UNIQUE(showtime_id, seat_id) - the real guard when two requests race past the pre-check
     * Any failure rolls the whole transaction back, so no partial booking is ever saved.
     */
    @Transactional
    public ReservationResponse create(User principal, ReservationRequest req) {
        expireStale();   // free seats whose hold has run out before checking availability

        Showtime showtime = showtimes.findById(req.showtimeId())
                .orElseThrow(() -> ApiException.notFound("Showtime not found"));
        if (!showtime.getStartTime().isAfter(LocalDateTime.now()))
            throw ApiException.badRequest("This showtime has already started");

        List<Long> seatIds = req.seatIds().stream().distinct().toList();
        List<Seat> chosen = seats.findByIdIn(seatIds);
        if (chosen.size() != seatIds.size()) throw ApiException.notFound("One or more seats do not exist");
        for (Seat s : chosen)
            if (!s.getHall().getId().equals(showtime.getHall().getId()))
                throw ApiException.badRequest("Seat " + s.label() + " is not in this hall");

        List<Long> already = reservationSeats.findTakenSeatIds(showtime.getId(), seatIds);
        if (!already.isEmpty()) throw ApiException.conflict(takenMessage(chosen, new HashSet<>(already)));

        Reservation r = new Reservation();
        r.setUser(users.getReferenceById(principal.getId()));
        r.setShowtime(showtime);
        r.setStatus(ReservationStatus.PENDING);
        r.setExpiresAt(LocalDateTime.now().plusMinutes(HOLD_MINUTES));
        BigDecimal total = BigDecimal.ZERO;
        for (Seat s : chosen) {
            BigDecimal price = seatPrice(showtime, s);      // price comes from the server, never from the client
            ReservationSeat rs = new ReservationSeat();
            rs.setReservation(r);
            rs.setShowtime(showtime);
            rs.setSeat(s);
            rs.setPrice(price);
            r.getSeats().add(rs);
            total = total.add(price);
        }
        r.setTotalPrice(total);
        try {
            reservations.saveAndFlush(r);      // INSERTs happen here; unique violation surfaces here
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("Some of the selected seats were just booked by someone else. Please pick again.");
        }
        return toResponse(r, false, null);
    }

    /** Step 2 - pay for a held reservation. Success -> CONFIRMED. */
    @Transactional
    public ReservationResponse pay(User principal, Long id, PaymentRequest req) {
        Reservation r = owned(principal, id);
        if (r.getStatus() == ReservationStatus.CONFIRMED) throw ApiException.conflict("Reservation is already paid");
        if (r.getStatus() != ReservationStatus.PENDING) throw ApiException.conflict("Reservation is " + r.getStatus());
        if (r.getExpiresAt().isBefore(LocalDateTime.now())) {
            expireStale();
            throw ApiException.conflict("Your seat hold expired. Please select seats again.");
        }
        String ref = gateway.charge(r.getTotalPrice(), req.method(), "RES-" + r.getId());   // 402 if declined
        Payment p = new Payment();
        p.setReservation(r);
        p.setAmount(r.getTotalPrice());
        p.setMethod(req.method());
        p.setProviderRef(ref);
        payments.save(p);
        r.setStatus(ReservationStatus.CONFIRMED);
        r.setExpiresAt(null);
        reservations.save(r);
        events.publishEvent(bookingEvent("CONFIRMED", r, ref));   // sent after commit, in the background
        return toResponse(r, false, ref);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> mine(User principal) {
        return reservations.findByUserIdOrderByShowtimeStartTimeDesc(principal.getId()).stream()
                .map(r -> toResponse(r, false, null)).toList();
    }

    /** Upcoming PENDING or CONFIRMED reservations can be cancelled by their owner (or an admin). Paid ones are refunded. */
    @Transactional
    public ReservationResponse cancel(User principal, Long id) {
        Reservation r = reservations.findById(id).orElseThrow(() -> ApiException.notFound("Reservation not found"));
        boolean owner = r.getUser().getId().equals(principal.getId());
        if (!owner && principal.getRole() != Role.ADMIN)
            throw ApiException.forbidden("You can only cancel your own reservations");
        if (r.getStatus() != ReservationStatus.PENDING && r.getStatus() != ReservationStatus.CONFIRMED)
            throw ApiException.conflict("Reservation is already " + r.getStatus());
        if (!r.getShowtime().getStartTime().isAfter(LocalDateTime.now()))
            throw ApiException.badRequest("Only upcoming reservations can be cancelled");

        String ref = null;
        if (r.getStatus() == ReservationStatus.CONFIRMED) {
            Payment p = payments.findByReservationId(r.getId()).orElse(null);
            if (p != null) {
                gateway.refund(p.getProviderRef(), p.getAmount());
                p.setStatus(PaymentStatus.REFUNDED);
                payments.save(p);
                ref = p.getProviderRef();
            }
        }
        r.setStatus(ReservationStatus.CANCELLED);
        r.setCancelledAt(LocalDateTime.now());
        r.setExpiresAt(null);
        r.getSeats().clear();                  // orphanRemoval deletes the rows -> seats become free again
        reservations.save(r);
        return toResponse(r, false, ref);
    }

    private BookingEvent bookingEvent(String type, Reservation r, String ref) {
        var st = r.getShowtime();
        var hall = st.getHall();
        return new BookingEvent(type, r.getId(), r.getUser().getName(), r.getUser().getEmail(), r.getUser().getPhone(),
                st.getMovie().getTitle(), hall.getTheater() == null ? "" : hall.getTheater().getName() + ", " + hall.getTheater().getCity(),
                hall.getName(), st.getStartTime(),
                r.getSeats().stream().map(x -> x.getSeat().label()).sorted().toList(), r.getTotalPrice(), ref);
    }

    /** Releases seats of PENDING reservations whose hold ran out. Called by the scheduler and before every booking. */
    @Transactional
    public int expireStale() {
        List<Reservation> stale = reservations.findByStatusAndExpiresAtBefore(ReservationStatus.PENDING, LocalDateTime.now());
        for (Reservation r : stale) {
            r.setStatus(ReservationStatus.EXPIRED);
            r.setExpiresAt(null);
            r.getSeats().clear();
        }
        reservations.saveAll(stale);
        return stale.size();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> adminList(Long showtimeId, int page, int size) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        var result = showtimeId == null
                ? reservations.findAllByOrderByCreatedAtDesc(pr)
                : reservations.findByShowtimeIdOrderByCreatedAtDesc(showtimeId, pr);
        return Map.of("items", result.getContent().stream().map(r -> toResponse(r, true, null)).toList(),
                "page", result.getNumber(), "totalPages", result.getTotalPages(),
                "totalElements", result.getTotalElements());
    }

    // ---- helpers
    /** Price of one seat for one showtime: base price x the seat category's multiplier (Silver 1.0, Gold 1.3, ...). */
    public static BigDecimal seatPrice(Showtime showtime, Seat seat) {
        BigDecimal m = seat.getPriceMultiplier() == null ? BigDecimal.ONE : seat.getPriceMultiplier();
        return showtime.getPrice().multiply(m).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private Reservation owned(User principal, Long id) {
        Reservation r = reservations.findById(id).orElseThrow(() -> ApiException.notFound("Reservation not found"));
        if (!r.getUser().getId().equals(principal.getId()))
            throw ApiException.forbidden("This is not your reservation");
        return r;
    }

    private String takenMessage(List<Seat> chosen, Set<Long> takenIds) {
        Map<Long, Seat> byId = chosen.stream().collect(Collectors.toMap(Seat::getId, Function.identity()));
        String labels = takenIds.stream().map(i -> byId.get(i).label()).sorted().collect(Collectors.joining(", "));
        return "Seat(s) already booked: " + labels;
    }

    private ReservationResponse toResponse(Reservation r, boolean includeUser, String paymentRef) {
        Showtime s = r.getShowtime();
        boolean live = r.getStatus() == ReservationStatus.PENDING || r.getStatus() == ReservationStatus.CONFIRMED;
        boolean cancellable = live && s.getStartTime().isAfter(LocalDateTime.now());
        List<String> labels = r.getSeats().stream().map(x -> x.getSeat().label()).sorted().toList();
        return new ReservationResponse(r.getId(), s.getId(), s.getMovie().getTitle(), s.getHall().getName(),
                s.getStartTime(), r.getStatus(), r.getTotalPrice(), labels, r.getCreatedAt(), r.getExpiresAt(),
                paymentRef, includeUser ? r.getUser().getEmail() : null, cancellable,
                s.getHall().getTheater() == null ? null : s.getHall().getTheater().getName(),
                s.getHall().getTheater() == null ? null : s.getHall().getTheater().getCity());
    }
}
