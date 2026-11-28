package com.cinema.model;

/**
 * PENDING   - seats are held for a few minutes, waiting for payment
 * CONFIRMED - paid
 * CANCELLED - cancelled by the user/admin (refunded if it was paid)
 * EXPIRED   - payment window passed, seats released
 */
public enum ReservationStatus { PENDING, CONFIRMED, CANCELLED, EXPIRED }
