package com.cinema.repository;

import com.cinema.model.Theater;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TheaterRepository extends JpaRepository<Theater, Long> {
    List<Theater> findByCityIgnoreCaseOrderByName(String city);

    List<Theater> findAllByOrderByCityAscNameAsc();

    @Query("select distinct t.city from Theater t order by t.city")
    List<String> findCities();
}
