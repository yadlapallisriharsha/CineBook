package com.cinema.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One row per booked seat. The UNIQUE(showtime_id, seat_id) constraint is the final guard against
 * double booking: whatever the application does, the database refuses a second booking of the same seat
 * for the same showtime. Rows are deleted when a reservation is cancelled, which frees the seat.
 */
@Entity
@Table(name = "reservation_seats",
        uniqueConstraints = @UniqueConstraint(name = "uq_showtime_seat", columnNames = {"showtime_id", "seat_id"}))
@Getter @Setter @NoArgsConstructor
public class ReservationSeat {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "showtime_id")
    private Showtime showtime;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "seat_id")
    private Seat seat;

    /** What this seat actually cost (showtime price x seat category multiplier). Revenue reports sum this column. */
    @Column(precision = 10, scale = 2)
    private java.math.BigDecimal price;
}
