package com.cinema.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every 30 s: release seats whose payment window has passed. */
@Component
@RequiredArgsConstructor
public class ReservationExpiryJob {
    private final ReservationService reservations;

    @Scheduled(fixedDelay = 30_000)
    public void run() { reservations.expireStale(); }
}
