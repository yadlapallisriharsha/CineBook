package com.cinema.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "seats",
        uniqueConstraints = @UniqueConstraint(name = "uq_seat_position", columnNames = {"hall_id", "row_label", "seat_number"}))
@Getter @Setter @NoArgsConstructor
public class Seat {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hall_id")
    private Hall hall;

    @Column(name = "row_label", nullable = false, length = 3)
    private String rowLabel;

    @Column(name = "seat_number", nullable = false)
    private Integer seatNumber;

    /** Section the seat belongs to, e.g. Silver / Gold / Premium. Null (older halls) is treated as "Standard". */
    @Column(length = 30)
    private String category;

    /** Seat price = showtime price x multiplier. Null is treated as 1.00. */
    @Column(name = "price_multiplier", precision = 4, scale = 2)
    private java.math.BigDecimal priceMultiplier;

    /** True if there is an aisle (walkway gap) between this seat and the next one in the row. */
    @Column(name = "aisle_after")
    private Boolean aisleAfter;

    public String label() { return rowLabel + seatNumber; }
}
