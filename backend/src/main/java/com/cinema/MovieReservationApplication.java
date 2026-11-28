package com.cinema;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class MovieReservationApplication {
    public static void main(String[] args) {
        SpringApplication.run(MovieReservationApplication.class, args);
    }
}
