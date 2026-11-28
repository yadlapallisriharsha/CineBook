package com.cinema.service;

import com.cinema.dto.Dtos.*;
import com.cinema.exception.ApiException;
import com.cinema.model.Genre;
import com.cinema.repository.GenreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GenreService {
    private final GenreRepository genres;

    public static GenreResponse toResponse(Genre g) { return new GenreResponse(g.getId(), g.getName()); }

    public List<GenreResponse> list() {
        return genres.findAll().stream().map(GenreService::toResponse).toList();
    }

    public GenreResponse create(GenreRequest r) {
        String name = r.name().trim();
        if (genres.existsByNameIgnoreCase(name)) throw ApiException.conflict("Genre already exists");
        return toResponse(genres.save(new Genre(name)));
    }
}
