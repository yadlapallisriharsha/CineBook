package com.cinema.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A screen inside a theater. Hall names are unique per theater ("Screen 1" can exist in every theater). */
@Entity
@Table(name = "halls",
        uniqueConstraints = @UniqueConstraint(name = "uq_hall_theater_name", columnNames = {"theater_id", "name"}))
@Getter @Setter @NoArgsConstructor
public class Hall {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String name;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "theater_id")
    private Theater theater;
}
