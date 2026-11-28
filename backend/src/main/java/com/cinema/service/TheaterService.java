package com.cinema.service;

import com.cinema.dto.Dtos.TheaterRequest;
import com.cinema.dto.Dtos.TheaterResponse;
import com.cinema.exception.ApiException;
import com.cinema.model.Theater;
import com.cinema.repository.TheaterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TheaterService {
    private final TheaterRepository theaters;

    public static TheaterResponse toResponse(Theater t) {
        return new TheaterResponse(t.getId(), t.getName(), t.getCity(), t.getAddress(), t.getLatitude(), t.getLongitude());
    }

    @Transactional(readOnly = true)
    public List<TheaterResponse> list(String city) {
        List<Theater> found = (city == null || city.isBlank())
                ? theaters.findAllByOrderByCityAscNameAsc()
                : theaters.findByCityIgnoreCaseOrderByName(city.trim());
        return found.stream().map(TheaterService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<String> cities() { return theaters.findCities(); }

    @Transactional
    public TheaterResponse create(TheaterRequest r) {
        Theater t = new Theater();
        apply(t, r);
        return toResponse(theaters.save(t));
    }

    @Transactional
    public TheaterResponse update(Long id, TheaterRequest r) {
        Theater t = theaters.findById(id).orElseThrow(() -> ApiException.notFound("Theater not found"));
        apply(t, r);
        return toResponse(theaters.save(t));
    }

    private void apply(Theater t, TheaterRequest r) {
        t.setName(r.name().trim());
        t.setCity(r.city().trim());
        t.setAddress(r.address());
        t.setLatitude(r.latitude());
        t.setLongitude(r.longitude());
    }
}
