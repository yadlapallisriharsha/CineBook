package com.cinema.service;

import com.cinema.dto.Dtos.*;
import com.cinema.exception.ApiException;
import com.cinema.model.Hall;
import com.cinema.model.Movie;
import com.cinema.model.Seat;
import com.cinema.model.Showtime;
import com.cinema.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ShowtimeService {
    /** Minutes of cleaning/turnover time added after every movie. */
    public static final int BUFFER_MINUTES = 15;

    private final ShowtimeRepository showtimes;
    private final MovieRepository movies;
    private final HallRepository halls;
    private final SeatRepository seats;
    private final ReservationRepository reservations;
    private final ReservationSeatRepository reservationSeats;

    public static ShowtimeResponse toResponse(Showtime s) {
        com.cinema.model.Theater t = s.getHall().getTheater();
        return new ShowtimeResponse(s.getId(), s.getMovie().getId(), s.getMovie().getTitle(),
                s.getHall().getId(), s.getHall().getName(), s.getStartTime(), s.getEndTime(), s.getPrice(),
                t == null ? null : t.getName(), t == null ? null : t.getCity());
    }

    @Transactional(readOnly = true)
    public List<ShowtimeResponse> list(Long movieId, LocalDate date) {
        LocalDateTime now = LocalDateTime.now();
        List<Showtime> found;
        if (date != null) {
            LocalDateTime from = date.equals(LocalDate.now()) ? now : date.atStartOfDay();
            found = showtimes.findByStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTime(from, date.plusDays(1).atStartOfDay());
        } else {
            found = showtimes.findByStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTime(now, now.plusYears(1));
        }
        return found.stream()
                .filter(s -> movieId == null || s.getMovie().getId().equals(movieId))
                .map(ShowtimeService::toResponse).toList();
    }

    /** Create: validates the slot, then inserts. The hall row is locked so two admins can't race. */
    @Transactional
    public ShowtimeResponse create(ShowtimeRequest r) {
        Showtime s = new Showtime();
        apply(s, r, -1L);
        return toResponse(showtimes.save(s));
    }

    @Transactional
    public ShowtimeResponse update(Long id, ShowtimeRequest r) {
        Showtime s = showtimes.findById(id).orElseThrow(() -> ApiException.notFound("Showtime not found"));
        if (reservations.existsByShowtimeId(id))
            throw ApiException.conflict("Showtime already has reservations and can no longer be changed");
        apply(s, r, id);
        return toResponse(showtimes.save(s));
    }

    @Transactional
    public void delete(Long id) {
        if (!showtimes.existsById(id)) throw ApiException.notFound("Showtime not found");
        if (reservations.existsByShowtimeId(id))
            throw ApiException.conflict("Showtime has reservations and cannot be deleted");
        showtimes.deleteById(id);
    }

    private void apply(Showtime s, ShowtimeRequest r, Long excludeId) {
        Movie movie = movies.findById(r.movieId()).orElseThrow(() -> ApiException.notFound("Movie not found"));
        Hall hall = halls.findByIdForUpdate(r.hallId()).orElseThrow(() -> ApiException.notFound("Hall not found"));
        if (!r.startTime().isAfter(LocalDateTime.now()))
            throw ApiException.badRequest("Showtime must start in the future");

        LocalDateTime end = r.startTime().plusMinutes(movie.getDurationMinutes() + BUFFER_MINUTES);
        if (showtimes.countOverlapping(hall.getId(), r.startTime(), end, excludeId) > 0)
            throw ApiException.conflict("Another showtime in " + hall.getName() + " overlaps with this slot");

        s.setMovie(movie);
        s.setHall(hall);
        s.setStartTime(r.startTime());
        s.setEndTime(end);
        s.setPrice(r.price());
    }

    /** Seat map for one showtime: every seat of the hall with an availability flag. */
    @Transactional(readOnly = true)
    public SeatMapResponse seatMap(Long showtimeId) {
        Showtime s = showtimes.findById(showtimeId).orElseThrow(() -> ApiException.notFound("Showtime not found"));
        Set<Long> taken = new HashSet<>(reservationSeats.findTakenSeatIds(showtimeId));
        List<SeatDto> grid = seats.findByHallIdOrderByRowLabelAscSeatNumberAsc(s.getHall().getId()).stream()
                .map((Seat x) -> new SeatDto(x.getId(), x.getRowLabel(), x.getSeatNumber(), !taken.contains(x.getId()),
                        x.getCategory() == null ? "Standard" : x.getCategory(),
                        ReservationService.seatPrice(s, x), Boolean.TRUE.equals(x.getAisleAfter())))
                .toList();
        return new SeatMapResponse(toResponse(s), grid);
    }
}
