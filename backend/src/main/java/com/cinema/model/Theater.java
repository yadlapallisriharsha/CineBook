package com.cinema.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A cinema building in a city. It has one or more halls (screens). */
@Entity
@Table(name = "theaters", indexes = @Index(name = "idx_theater_city", columnList = "city"))
@Getter @Setter @NoArgsConstructor
public class Theater {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(length = 300)
    private String address;

    /** Optional map coordinates, used for the "near me" distance calculation. */
    private Double latitude;
    private Double longitude;
}
