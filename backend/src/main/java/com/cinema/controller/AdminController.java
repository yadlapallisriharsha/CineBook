package com.cinema.controller;

import com.cinema.dto.Dtos.*;
import com.cinema.service.AuthService;
import com.cinema.service.ReportService;
import com.cinema.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Everything under /api/admin/** requires ROLE_ADMIN (see SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AuthService auth;
    private final ReservationService reservations;
    private final ReportService reports;
    private final com.cinema.service.TmdbService tmdb;

    /** Admin "add movie" helper: search TMDB by title... */
    @GetMapping("/tmdb/search")
    public List<TmdbSearchItem> tmdbSearch(@RequestParam String query) { return tmdb.search(query.trim()); }

    /** ...then fetch poster, description, runtime, genres, director and cast for the chosen result. */
    @GetMapping("/tmdb/movies/{tmdbId}")
    public TmdbMovieDetails tmdbMovie(@PathVariable Long tmdbId) { return tmdb.details(tmdbId); }

    @GetMapping("/users")
    public List<UserResponse> users() { return auth.listUsers(); }

    @PatchMapping("/users/{id}/promote")
    public UserResponse promote(@PathVariable Long id) { return auth.promote(id); }

    @GetMapping("/reservations")
    public Map<String, Object> reservations(@RequestParam(required = false) Long showtimeId,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return reservations.adminList(showtimeId, page, size);
    }

    @GetMapping("/reports/summary")
    public SummaryReport summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.summary(from, to);
    }

    @GetMapping("/reports/showtimes")
    public List<ShowtimeReport> byShowtime(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.byShowtime(from, to);
    }

    @GetMapping("/reports/movies")
    public List<MovieReport> byMovie(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.byMovie(from, to);
    }
}
