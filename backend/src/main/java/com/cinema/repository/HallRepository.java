package com.cinema.repository;

import com.cinema.model.Hall;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface HallRepository extends JpaRepository<Hall, Long> {

    /** Halls created before theaters existed; the seeder assigns them to a default theater. */
    List<Hall> findByTheaterIsNull();

    /** SELECT ... FOR UPDATE on the hall row: serialises concurrent showtime creation for the same hall. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Hall h where h.id = :id")
    Optional<Hall> findByIdForUpdate(@Param("id") Long id);
}
