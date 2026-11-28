package com.cinema.service;

import com.cinema.dto.Dtos.*;
import com.cinema.model.ReservationStatus;
import com.cinema.model.Showtime;
import com.cinema.repository.ReservationRepository;
import com.cinema.repository.SeatRepository;
import com.cinema.repository.ShowtimeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin reporting. Revenue = seats currently booked x showtime price. Cancelled reservations
 * release their seat rows, so they are automatically excluded from sales and revenue.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {
    private final ShowtimeRepository showtimes;
    private final SeatRepository seats;
    private final ReservationRepository reservations;

    public List<ShowtimeReport> byShowtime(LocalDate from, LocalDate to) {
        Map<Long, Long> capacityCache = new HashMap<>();
        return showtimes.salesByShowtime(start(from), end(to)).stream().map(row -> {
            Showtime s = (Showtime) row[0];
            long sold = (Long) row[1];
            long cap = capacityCache.computeIfAbsent(s.getHall().getId(), seats::countByHallId);
            return new ShowtimeReport(s.getId(), s.getMovie().getTitle(), s.getHall().getName(), s.getStartTime(),
                    cap, sold, percent(sold, cap), row[2] == null ? BigDecimal.ZERO : (BigDecimal) row[2]);
        }).toList();
    }

    public List<MovieReport> byMovie(LocalDate from, LocalDate to) {
        return showtimes.salesByMovie(start(from), end(to)).stream()
                .map(r -> new MovieReport((Long) r[0], (String) r[1], (Long) r[2], (BigDecimal) r[3])).toList();
    }

    public SummaryReport summary(LocalDate from, LocalDate to) {
        List<ShowtimeReport> rows = byShowtime(from, to);
        long sold = rows.stream().mapToLong(ShowtimeReport::seatsSold).sum();
        long cap = rows.stream().mapToLong(ShowtimeReport::capacity).sum();
        BigDecimal revenue = rows.stream().map(ShowtimeReport::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new SummaryReport(
                reservations.countByStatusBetween(ReservationStatus.CONFIRMED, start(from), end(to)),
                reservations.countByStatusBetween(ReservationStatus.CANCELLED, start(from), end(to)),
                rows.size(), sold, cap, percent(sold, cap), revenue);
    }

    // Defaults: 30 days back to 30 days ahead; 'to' is inclusive.
    private LocalDateTime start(LocalDate from) { return (from == null ? LocalDate.now().minusDays(30) : from).atStartOfDay(); }
    private LocalDateTime end(LocalDate to) { return (to == null ? LocalDate.now().plusDays(30) : to).plusDays(1).atStartOfDay(); }
    private double percent(long sold, long cap) {
        return cap == 0 ? 0 : BigDecimal.valueOf(sold * 100.0 / cap).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}
