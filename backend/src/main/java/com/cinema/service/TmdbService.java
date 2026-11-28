package com.cinema.service;

import com.cinema.dto.Dtos.TmdbMovieDetails;
import com.cinema.dto.Dtos.TmdbSearchItem;
import com.cinema.exception.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Looks movies up on TMDB (The Movie Database, https://www.themoviedb.org) so an admin can type a title
 * and get poster, description, runtime, genres, director and cast filled in automatically.
 * The API key stays on the server; the browser only talks to our own /api/admin/tmdb/* endpoints.
 */
@Service
public class TmdbService {
    private final RestClient http;
    private final String apiKey;
    private final String imageBase;
    private final boolean bearer;     // v4 "Read Access Token" (starts with eyJ) vs classic v3 API key

    public TmdbService(@Value("${app.tmdb.api-key}") String apiKey,
                       @Value("${app.tmdb.base-url}") String baseUrl,
                       @Value("${app.tmdb.image-base-url}") String imageBase) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.imageBase = imageBase;
        this.bearer = this.apiKey.startsWith("eyJ");
        this.http = RestClient.builder().baseUrl(baseUrl).build();
    }

    public List<TmdbSearchItem> search(String query) {
        JsonNode root = call("/search/movie", Map.of("query", query, "include_adult", "false"));
        List<TmdbSearchItem> out = new ArrayList<>();
        for (JsonNode n : root.path("results")) {
            if (out.size() >= 10) break;
            out.add(new TmdbSearchItem(n.path("id").asLong(), n.path("title").asText(""),
                    year(n.path("release_date").asText("")), poster(n), text(n, "overview")));
        }
        return out;
    }

    public TmdbMovieDetails details(Long tmdbId) {
        JsonNode m = call("/movie/" + tmdbId, Map.of("append_to_response", "credits"));

        List<String> genres = new ArrayList<>();
        for (JsonNode g : m.path("genres")) genres.add(g.path("name").asText());

        List<String> directors = new ArrayList<>();
        for (JsonNode c : m.path("credits").path("crew"))
            if ("Director".equals(c.path("job").asText())) directors.add(c.path("name").asText());

        List<String> cast = new ArrayList<>();
        for (JsonNode c : m.path("credits").path("cast")) {
            if (cast.size() >= 6) break;
            cast.add(c.path("name").asText());
        }

        int runtime = m.path("runtime").asInt(0);
        return new TmdbMovieDetails(m.path("title").asText(""), text(m, "overview"), poster(m),
                runtime > 0 ? runtime : 120,                       // TMDB sometimes has no runtime
                String.join(", ", directors), String.join(", ", cast),
                year(m.path("release_date").asText("")), genres);
    }

    // ---- helpers
    private JsonNode call(String path, Map<String, String> params) {
        if (apiKey.isBlank())
            throw ApiException.badRequest("TMDB is not configured. Set TMDB_API_KEY (free key from themoviedb.org) and restart the backend.");
        Map<String, String> vars = new HashMap<>(params);
        if (!bearer) vars.put("api_key", apiKey);
        try {
            return http.get()
                    .uri(b -> {
                        b.path(path);
                        vars.keySet().forEach(k -> b.queryParam(k, "{" + k + "}"));
                        return b.build(vars);
                    })
                    .headers(h -> { if (bearer) h.setBearerAuth(apiKey); })
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) throw ApiException.notFound("Movie not found on TMDB");
            if (e.getStatusCode().value() == 401) throw new ApiException(HttpStatus.BAD_GATEWAY, "TMDB rejected the API key");
            throw new ApiException(HttpStatus.BAD_GATEWAY, "TMDB error " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Could not reach TMDB. Check the server's internet connection.");
        }
    }

    private String poster(JsonNode n) {
        String p = n.path("poster_path").asText("");
        return p.isBlank() ? null : imageBase + p;
    }

    private String text(JsonNode n, String field) {
        String s = n.path(field).asText("");
        return s.isBlank() ? null : s;
    }

    private Integer year(String date) {
        try { return date.length() >= 4 ? Integer.valueOf(date.substring(0, 4)) : null; }
        catch (NumberFormatException e) { return null; }
    }
}
