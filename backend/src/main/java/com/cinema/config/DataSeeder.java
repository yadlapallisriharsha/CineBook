package com.cinema.config;

import com.cinema.dto.Dtos.*;
import com.cinema.model.*;
import com.cinema.repository.*;
import com.cinema.service.HallService;
import com.cinema.service.ShowtimeService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Seeds the initial admin (always) and demo theaters/halls/movies/showtimes (once, if enabled). */
@Component
@Order(2)
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;
    private final GenreRepository genres;
    private final MovieRepository movies;
    private final TheaterRepository theaters;
    private final HallRepository hallRepo;
    private final PasswordEncoder encoder;
    private final HallService halls;
    private final ShowtimeService showtimes;

    @Value("${app.admin.name}") private String adminName;
    @Value("${app.admin.email}") private String adminEmail;
    @Value("${app.admin.password}") private String adminPassword;
    @Value("${app.seed.demo-data}") private boolean demo;

    @Override
    public void run(String... args) {
        if (!users.existsByEmail(adminEmail.toLowerCase())) {
            User admin = new User();
            admin.setName(adminName);
            admin.setEmail(adminEmail.toLowerCase());
            admin.setPasswordHash(encoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            users.save(admin);
            log.info("Seeded admin user {}", adminEmail);
        }
        adoptLegacyHalls();
        if (demo && movies.count() == 0) seedDemo();
    }

    /** Halls created before theaters existed get attached to a default theater. */
    private void adoptLegacyHalls() {
        List<Hall> legacy = hallRepo.findByTheaterIsNull();
        if (legacy.isEmpty()) return;
        Theater target = theaters.findAllByOrderByCityAscNameAsc().stream().findFirst()
                .orElseGet(() -> theaters.save(theater("CineBook Main", "Hyderabad", "Main Road", 17.3850, 78.4867)));
        legacy.forEach(h -> h.setTheater(target));
        hallRepo.saveAll(legacy);
        log.info("Assigned {} existing hall(s) to theater '{}'", legacy.size(), target.getName());
    }

    private void seedDemo() {
        Genre scifi = genres.save(new Genre("Sci-Fi"));
        Genre action = genres.save(new Genre("Action"));
        Genre drama = genres.save(new Genre("Drama"));
        Genre comedy = genres.save(new Genre("Comedy"));
        genres.save(new Genre("Thriller"));

        Theater grand = theaters.save(theater("CineBook Grand", "Hyderabad", "Banjara Hills, Road No. 12", 17.4126, 78.4482));
        Theater plaza = theaters.save(theater("CineBook Plaza", "Hyderabad", "Kukatpally Housing Board", 17.4948, 78.3996));
        Theater central = theaters.save(theater("CineBook Central", "Vijayawada", "MG Road", 16.5062, 80.6480));

        // Realistic layouts: sections go front (cheap) -> back (premium), with walkway aisles
        var g1 = halls.create(new HallRequest("Screen 1", null, null, grand.getId(), null, List.of(
                new SectionRequest("Silver", 3, 12, new BigDecimal("1.00"), List.of(4, 8)),
                new SectionRequest("Gold", 3, 12, new BigDecimal("1.30"), List.of(4, 8)),
                new SectionRequest("Premium", 2, 10, new BigDecimal("1.80"), List.of(5)))));
        var g2 = halls.create(new HallRequest("Screen 2", 6, 12, grand.getId(), List.of(4, 8), null));
        var p1 = halls.create(new HallRequest("Screen 1", null, null, plaza.getId(), null, List.of(
                new SectionRequest("Silver", 3, 10, new BigDecimal("1.00"), List.of(5)),
                new SectionRequest("Gold", 3, 10, new BigDecimal("1.25"), List.of(5)))));
        var c1 = halls.create(new HallRequest("Screen 1", 7, 10, central.getId(), List.of(5), null));

        Movie m1 = movie("Inception", "A thief who steals secrets through dreams is given a final, impossible job.", 148, Set.of(scifi, action));
        Movie m2 = movie("Interstellar", "Explorers travel through a wormhole in search of a new home for humanity.", 169, Set.of(scifi, drama));
        Movie m3 = movie("The Grand Escape", "A group of friends plan the funniest prison break ever attempted.", 112, Set.of(comedy, action));

        LocalDate d = LocalDate.now().plusDays(1);
        for (int i = 0; i < 3; i++) {
            LocalDate day = d.plusDays(i);
            add(m1, g1.id(), day, LocalTime.of(14, 0), "250");
            add(m1, g1.id(), day, LocalTime.of(18, 0), "300");
            add(m2, g2.id(), day, LocalTime.of(15, 30), "280");
            add(m2, g2.id(), day, LocalTime.of(20, 0), "320");
            add(m3, g1.id(), day, LocalTime.of(21, 30), "200");
            add(m1, p1.id(), day, LocalTime.of(16, 0), "220");
            add(m3, p1.id(), day, LocalTime.of(19, 30), "180");
            add(m2, c1.id(), day, LocalTime.of(17, 0), "200");
            add(m3, c1.id(), day, LocalTime.of(20, 30), "150");
        }
        log.info("Seeded demo data");
    }

    private Theater theater(String name, String city, String address, double lat, double lng) {
        Theater t = new Theater();
        t.setName(name);
        t.setCity(city);
        t.setAddress(address);
        t.setLatitude(lat);
        t.setLongitude(lng);
        return t;
    }

    private Movie movie(String title, String desc, int minutes, Set<Genre> g) {
        Movie m = new Movie();
        m.setTitle(title);
        m.setDescription(desc);
        m.setDurationMinutes(minutes);
        m.setPosterUrl("https://placehold.co/300x450/1b1b2f/e50914?text=" + title.replace(' ', '+'));
        m.setGenres(new HashSet<>(g));
        return movies.save(m);
    }

    private void add(Movie m, Long hallId, LocalDate day, LocalTime t, String price) {
        showtimes.create(new ShowtimeRequest(m.getId(), hallId, day.atTime(t), new BigDecimal(price)));
    }
}
