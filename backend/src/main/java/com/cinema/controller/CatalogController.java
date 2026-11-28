package com.cinema.controller;

import com.cinema.dto.Dtos.*;
import com.cinema.service.GenreService;
import com.cinema.service.HallService;
import com.cinema.service.MovieService;
import com.cinema.service.ShowtimeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Movies, genres, halls and showtimes. Writes are restricted to ADMIN in SecurityConfig. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CatalogController {
    private final MovieService movies;
    private final GenreService genres;
    private final HallService halls;
    private final com.cinema.service.TheaterService theaters;
    private final ShowtimeService showtimes;

    // ---- movies
    @GetMapping("/movies")
    public List<MovieResponse> movies(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                      @RequestParam(required = false) Long genreId,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(required = false) String city,
                                      @RequestParam(required = false) Long theaterId) {
        return movies.list(date, genreId, q, city, theaterId);
    }

    @GetMapping("/movies/{id}")
    public MovieResponse movie(@PathVariable Long id) { return movies.get(id); }

    @PostMapping("/movies")
    @ResponseStatus(HttpStatus.CREATED)
    public MovieResponse createMovie(@Valid @RequestBody MovieRequest r) { return movies.create(r); }

    @PutMapping("/movies/{id}")
    public MovieResponse updateMovie(@PathVariable Long id, @Valid @RequestBody MovieRequest r) { return movies.update(id, r); }

    @DeleteMapping("/movies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMovie(@PathVariable Long id) { movies.delete(id); }

    // ---- genres
    @GetMapping("/genres")
    public List<GenreResponse> genres() { return genres.list(); }

    @PostMapping("/genres")
    @ResponseStatus(HttpStatus.CREATED)
    public GenreResponse createGenre(@Valid @RequestBody GenreRequest r) { return genres.create(r); }

    // ---- theaters (cinemas in a city)
    @GetMapping("/theaters")
    public List<TheaterResponse> theaters(@RequestParam(required = false) String city) { return theaters.list(city); }

    @GetMapping("/theaters/cities")
    public List<String> cities() { return theaters.cities(); }

    @PostMapping("/theaters")
    @ResponseStatus(HttpStatus.CREATED)
    public TheaterResponse createTheater(@Valid @RequestBody TheaterRequest r) { return theaters.create(r); }

    @PutMapping("/theaters/{id}")
    public TheaterResponse updateTheater(@PathVariable Long id, @Valid @RequestBody TheaterRequest r) { return theaters.update(id, r); }

    // ---- halls
    @GetMapping("/halls")
    public List<HallResponse> halls() { return halls.list(); }

    @PostMapping("/halls")
    @ResponseStatus(HttpStatus.CREATED)
    public HallResponse createHall(@Valid @RequestBody HallRequest r) { return halls.create(r); }

    // ---- showtimes
    @GetMapping("/showtimes")
    public List<ShowtimeResponse> showtimes(@RequestParam(required = false) Long movieId,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return showtimes.list(movieId, date);
    }

    @GetMapping("/showtimes/{id}/seats")
    public SeatMapResponse seats(@PathVariable Long id) { return showtimes.seatMap(id); }

    @PostMapping("/showtimes")
    @ResponseStatus(HttpStatus.CREATED)
    public ShowtimeResponse createShowtime(@Valid @RequestBody ShowtimeRequest r) { return showtimes.create(r); }

    @PutMapping("/showtimes/{id}")
    public ShowtimeResponse updateShowtime(@PathVariable Long id, @Valid @RequestBody ShowtimeRequest r) { return showtimes.update(id, r); }

    @DeleteMapping("/showtimes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteShowtime(@PathVariable Long id) { showtimes.delete(id); }
}
