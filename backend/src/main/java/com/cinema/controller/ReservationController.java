package com.cinema.controller;

import com.cinema.dto.Dtos.*;
import com.cinema.model.User;
import com.cinema.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Any logged-in user. */
@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationController {
    private final ReservationService service;

    /** Step 1: hold seats (PENDING for 5 minutes). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse reserve(@AuthenticationPrincipal User user, @Valid @RequestBody ReservationRequest r) {
        return service.create(user, r);
    }

    /** Step 2: pay -> CONFIRMED. */
    @PostMapping("/{id}/pay")
    public ReservationResponse pay(@AuthenticationPrincipal User user, @PathVariable Long id,
                                   @Valid @RequestBody PaymentRequest r) {
        return service.pay(user, id, r);
    }

    @GetMapping("/me")
    public List<ReservationResponse> mine(@AuthenticationPrincipal User user) { return service.mine(user); }

    @DeleteMapping("/{id}")
    public ReservationResponse cancel(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return service.cancel(user, id);
    }
}
