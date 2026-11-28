package com.cinema.repository;

import com.cinema.model.Showtime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {

    List<Showtime> findByStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTime(LocalDateTime from, LocalDateTime to);

    List<Showtime> findByMovieIdAndStartTimeGreaterThanEqualOrderByStartTime(Long movieId, LocalDateTime from);

    List<Showtime> findByMovieId(Long movieId);

    /** Two intervals overlap iff newStart < existingEnd AND newEnd > existingStart. */
    @Query("""
            select count(s) from Showtime s
            where s.hall.id = :hallId and s.startTime < :end and s.endTime > :start and s.id <> :excludeId
            """)
    long countOverlapping(@Param("hallId") Long hallId, @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end, @Param("excludeId") Long excludeId);

    /** Report: seats sold per showtime (LEFT JOIN keeps showtimes with zero sales). */
    @Query("""
            select s, count(rs), sum(rs.price) from Showtime s
            left join ReservationSeat rs on rs.showtime = s
                 and rs.reservation.id in (select r.id from Reservation r
                                           where r.status = com.cinema.model.ReservationStatus.CONFIRMED)
            where s.startTime >= :from and s.startTime < :to
            group by s
            order by s.startTime desc
            """)
    List<Object[]> salesByShowtime(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Report: seats sold and revenue per movie. */
    @Query("""
            select m.id, m.title, count(rs), sum(rs.price)
            from ReservationSeat rs join rs.showtime s join s.movie m
            where s.startTime >= :from and s.startTime < :to
              and rs.reservation.status = com.cinema.model.ReservationStatus.CONFIRMED
            group by m.id, m.title
            order by sum(rs.price) desc
            """)
    List<Object[]> salesByMovie(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
