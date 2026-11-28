package com.cinema.service;

import com.cinema.dto.Dtos.*;
import com.cinema.exception.ApiException;
import com.cinema.model.Hall;
import com.cinema.model.Seat;
import com.cinema.model.Theater;
import com.cinema.repository.HallRepository;
import com.cinema.repository.SeatRepository;
import com.cinema.repository.TheaterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class HallService {
    private final HallRepository halls;
    private final SeatRepository seats;
    private final TheaterRepository theaters;

    private static HallResponse toResponse(Hall h, long capacity) {
        Theater t = h.getTheater();
        return new HallResponse(h.getId(), h.getName(), capacity,
                t == null ? null : t.getId(), t == null ? null : t.getName(), t == null ? null : t.getCity());
    }

    @Transactional(readOnly = true)
    public List<HallResponse> list() {
        return halls.findAll().stream()
                .map(h -> toResponse(h, seats.countByHallId(h.getId())))
                .toList();
    }

    /**
     * Creates a hall inside a theater and generates its seats.
     * Sections are listed front to back (closest to the screen first); rows are lettered A, B, C... continuously
     * across sections, so a typical hall is Silver (front) -> Gold (middle) -> Premium (back), each with its own
     * price multiplier and optional aisles (walkway gaps after given seat numbers).
     */
    @Transactional
    public HallResponse create(HallRequest r) {
        List<SectionRequest> sections = (r.sections() != null && !r.sections().isEmpty())
                ? r.sections()
                : List.of(simpleSection(r));
        int totalRows = sections.stream().mapToInt(SectionRequest::rows).sum();
        if (totalRows > 26) throw ApiException.badRequest("A hall can have at most 26 rows in total");

        Theater theater = theaters.findById(r.theaterId())
                .orElseThrow(() -> ApiException.notFound("Theater not found"));
        Hall h = new Hall();
        h.setName(r.name().trim());
        h.setTheater(theater);
        try {
            h = halls.saveAndFlush(h);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw ApiException.conflict("This theater already has a hall with that name");
        }

        List<Seat> grid = new ArrayList<>();
        int rowIndex = 0;
        for (SectionRequest sec : sections) {
            Set<Integer> aisles = sec.aisles() == null ? Set.of() : new HashSet<>(sec.aisles());
            BigDecimal multiplier = sec.priceMultiplier() == null ? BigDecimal.ONE : sec.priceMultiplier();
            for (int i = 0; i < sec.rows(); i++) {
                String rowLabel = String.valueOf((char) ('A' + rowIndex++));
                for (int n = 1; n <= sec.seatsPerRow(); n++) {
                    Seat s = new Seat();
                    s.setHall(h);
                    s.setRowLabel(rowLabel);
                    s.setSeatNumber(n);
                    s.setCategory(sec.name().trim());
                    s.setPriceMultiplier(multiplier);
                    s.setAisleAfter(aisles.contains(n) && n < sec.seatsPerRow());
                    grid.add(s);
                }
            }
        }
        seats.saveAll(grid);
        return toResponse(h, grid.size());
    }

    private SectionRequest simpleSection(HallRequest r) {
        if (r.rows() == null || r.seatsPerRow() == null)
            throw ApiException.badRequest("Give rows and seats per row, or at least one section");
        return new SectionRequest("Standard", r.rows(), r.seatsPerRow(), BigDecimal.ONE, r.aisles());
    }
}
