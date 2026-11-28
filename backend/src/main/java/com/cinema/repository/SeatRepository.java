package com.cinema.repository;

import com.cinema.model.Seat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findByHallIdOrderByRowLabelAscSeatNumberAsc(Long hallId);
    long countByHallId(Long hallId);
    List<Seat> findByIdIn(Collection<Long> ids);
}
