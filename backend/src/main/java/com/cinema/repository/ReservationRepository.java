package com.cinema.repository;

import com.cinema.model.Reservation;
import com.cinema.model.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByUserIdOrderByShowtimeStartTimeDesc(Long userId);

    Page<Reservation> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<Reservation> findByShowtimeIdOrderByCreatedAtDesc(Long showtimeId, Pageable pageable);

    List<Reservation> findByStatusAndExpiresAtBefore(ReservationStatus status, LocalDateTime time);

    boolean existsByShowtimeId(Long showtimeId);

    boolean existsByShowtimeMovieId(Long movieId);

    @Query("""
            select count(r) from Reservation r
            where r.status = :status and r.showtime.startTime >= :from and r.showtime.startTime < :to
            """)
    long countByStatusBetween(@Param("status") ReservationStatus status,
                              @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
