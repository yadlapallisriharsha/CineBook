package com.cinema.service;

import com.cinema.dto.Dtos.*;
import com.cinema.exception.ApiException;
import com.cinema.model.Genre;
import com.cinema.model.Movie;
import com.cinema.model.Showtime;
import com.cinema.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MovieService {
    private final MovieRepository movies;
    private final GenreRepository genres;
    private final ShowtimeRepository showtimes;
    private final SeatRepository seats;
    private final ReservationSeatRepository reservationSeats;
    private final ReservationRepository reservations;

    /**
     * Browse movies.
     *  - date given  -> only movies that have a (still upcoming) showtime on that date, with those showtimes
     *  - no date     -> all movies, each with its upcoming showtimes
     */
    @Transactional(readOnly = true)
    public List<MovieResponse> list(LocalDate date, Long genreId, String q, String city, Long theaterId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from;
        LocalDateTime to;
        if (date != null) {
            from = date.equals(LocalDate.now()) ? now : date.atStartOfDay();
            to = date.plusDays(1).atStartOfDay();
        } else {
            from = now;
            to = now.plusYears(1);
        }
        boolean cityGiven = city != null && !city.isBlank();
        List<Showtime> slots = showtimes.findByStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTime(from, to)
                .stream()
                .filter(s -> theaterId == null
                        || (s.getHall().getTheater() != null && s.getHall().getTheater().getId().equals(theaterId)))
                .filter(s -> !cityGiven
                        || (s.getHall().getTheater() != null && s.getHall().getTheater().getCity().equalsIgnoreCase(city.trim())))
                .toList();
        boolean restrict = date != null || cityGiven || theaterId != null;   // only movies that actually have a matching show
        Map<Long, List<Showtime>> byMovie = slots.stream()
                .collect(Collectors.groupingBy(s -> s.getMovie().getId(), LinkedHashMap::new, Collectors.toList()));
        Map<Long, Long> sold = soldCounts(slots);
        Map<Long, Long> capacity = new HashMap<>();

        String needle = q == null ? "" : q.trim().toLowerCase();
        return movies.findAll().stream()
                .filter(m -> !restrict || byMovie.containsKey(m.getId()))
                .filter(m -> genreId == null || m.getGenres().stream().anyMatch(g -> g.getId().equals(genreId)))
                .filter(m -> needle.isEmpty() || m.getTitle().toLowerCase().contains(needle))
                .sorted(Comparator.comparing(Movie::getTitle, String.CASE_INSENSITIVE_ORDER))
                .map(m -> toResponse(m, byMovie.getOrDefault(m.getId(), List.of()), sold, capacity))
                .toList();
    }

    @Transactional(readOnly = true)
    public MovieResponse get(Long id) {
        Movie m = find(id);
        List<Showtime> slots = showtimes.findByMovieIdAndStartTimeGreaterThanEqualOrderByStartTime(id, LocalDateTime.now());
        return toResponse(m, slots, soldCounts(slots), new HashMap<>());
    }

    @Transactional
    public MovieResponse create(MovieRequest r) {
        Movie m = new Movie();
        apply(m, r);
        return toResponse(movies.save(m), List.of(), Map.of(), new HashMap<>());
    }

    @Transactional
    public MovieResponse update(Long id, MovieRequest r) {
        Movie m = find(id);
        apply(m, r);
        return toResponse(movies.save(m), List.of(), Map.of(), new HashMap<>());
    }

    @Transactional
    public void delete(Long id) {
        Movie m = find(id);
        if (reservations.existsByShowtimeMovieId(id))
            throw ApiException.conflict("Movie has reservations; it cannot be deleted");
        showtimes.deleteAll(showtimes.findByMovieId(id));
        movies.delete(m);
    }

    // ---- helpers
    private Movie find(Long id) {
        return movies.findById(id).orElseThrow(() -> ApiException.notFound("Movie not found"));
    }

    private void apply(Movie m, MovieRequest r) {
        m.setTitle(r.title().trim());
        m.setDescription(r.description());
        m.setPosterUrl(r.posterUrl());
        m.setDurationMinutes(r.durationMinutes());
        m.setDirector(r.director());
        m.setCastMembers(r.castMembers());
        m.setReleaseYear(r.releaseYear());
        Set<Long> ids = r.genreIds() == null ? Set.of() : r.genreIds();
        List<Genre> found = genres.findAllById(ids);
        if (found.size() != ids.size()) throw ApiException.notFound("One or more genres do not exist");
        m.setGenres(new HashSet<>(found));
    }

    private Map<Long, Long> soldCounts(List<Showtime> slots) {
        if (slots.isEmpty()) return Map.of();
        Map<Long, Long> out = new HashMap<>();
        for (Object[] row : reservationSeats.countByShowtimeIds(slots.stream().map(Showtime::getId).toList()))
            out.put((Long) row[0], (Long) row[1]);
        return out;
    }

    private MovieResponse toResponse(Movie m, List<Showtime> slots, Map<Long, Long> sold, Map<Long, Long> capacityCache) {
        List<ShowtimeBrief> briefs = slots.stream().map(s -> {
            long cap = capacityCache.computeIfAbsent(s.getHall().getId(), seats::countByHallId);
            com.cinema.model.Theater t = s.getHall().getTheater();
            return new ShowtimeBrief(s.getId(), s.getStartTime(), s.getEndTime(), s.getHall().getName(),
                    s.getPrice(), cap - sold.getOrDefault(s.getId(), 0L),
                    t == null ? null : t.getId(), t == null ? null : t.getName(), t == null ? null : t.getCity(),
                    t == null ? null : t.getAddress(), t == null ? null : t.getLatitude(), t == null ? null : t.getLongitude());
        }).toList();
        return new MovieResponse(m.getId(), m.getTitle(), m.getDescription(), m.getPosterUrl(), m.getDurationMinutes(),
                m.getDirector(), m.getCastMembers(), m.getReleaseYear(),
                m.getGenres().stream().map(GenreService::toResponse).sorted(Comparator.comparing(GenreResponse::name)).toList(),
                briefs);
    }
}
