package com.cinema.repository;

import com.cinema.model.ReservationSeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ReservationSeatRepository extends JpaRepository<ReservationSeat, Long> {

    @Query("select rs.seat.id from ReservationSeat rs where rs.showtime.id = :showtimeId")
    List<Long> findTakenSeatIds(@Param("showtimeId") Long showtimeId);

    @Query("select rs.seat.id from ReservationSeat rs where rs.showtime.id = :showtimeId and rs.seat.id in :seatIds")
    List<Long> findTakenSeatIds(@Param("showtimeId") Long showtimeId, @Param("seatIds") Collection<Long> seatIds);

    long countByShowtimeId(Long showtimeId);

    @Query("select rs.showtime.id, count(rs) from ReservationSeat rs where rs.showtime.id in :ids group by rs.showtime.id")
    List<Object[]> countByShowtimeIds(@Param("ids") Collection<Long> ids);
}
