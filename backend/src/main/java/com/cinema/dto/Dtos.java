package com.cinema.dto;

import com.cinema.model.ReservationStatus;
import com.cinema.model.Role;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** All request/response payloads, grouped as nested records. */
public final class Dtos {
    private Dtos() {}

    // ---- auth / users
    public record SignupRequest(@NotBlank @Size(max = 100) String name,
                                @NotBlank @Email String email,
                                @NotBlank @Size(min = 8, max = 100) String password) {}
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record UserResponse(Long id, String name, String email, Role role) {}
    public record AuthResponse(String token, UserResponse user) {}

    // ---- genres / movies
    public record GenreRequest(@NotBlank @Size(max = 60) String name) {}
    public record GenreResponse(Long id, String name) {}
    public record MovieRequest(@NotBlank @Size(max = 200) String title,
                               String description,
                               @Size(max = 500) String posterUrl,
                               @NotNull @Min(1) Integer durationMinutes,
                               @Size(max = 200) String director,
                               @Size(max = 1000) String castMembers,
                               Integer releaseYear,
                               Set<Long> genreIds) {}
    public record ShowtimeBrief(Long id, LocalDateTime startTime, LocalDateTime endTime, String hallName,
                                BigDecimal price, long availableSeats,
                                Long theaterId, String theaterName, String city, String address,
                                Double latitude, Double longitude) {}
    public record MovieResponse(Long id, String title, String description, String posterUrl, Integer durationMinutes,
                                String director, String castMembers, Integer releaseYear,
                                List<GenreResponse> genres, List<ShowtimeBrief> showtimes) {}

    // ---- TMDB lookup (admin)
    public record TmdbSearchItem(Long tmdbId, String title, Integer year, String posterUrl, String overview) {}
    public record TmdbMovieDetails(String title, String description, String posterUrl, Integer durationMinutes,
                                   String director, String castMembers, Integer releaseYear, List<String> genres) {}

    // ---- halls / showtimes / seats
    public record TheaterRequest(@NotBlank @Size(max = 120) String name,
                                 @NotBlank @Size(max = 80) String city,
                                 @Size(max = 300) String address,
                                 @DecimalMin("-90") @DecimalMax("90") Double latitude,
                                 @DecimalMin("-180") @DecimalMax("180") Double longitude) {}
    public record TheaterResponse(Long id, String name, String city, String address, Double latitude, Double longitude) {}
    /** One block of rows with the same seats-per-row and price tier, e.g. "Gold: 3 rows x 12 seats, x1.3, aisles after seat 4 and 8". */
    public record SectionRequest(@NotBlank @Size(max = 30) String name,
                                 @NotNull @Min(1) @Max(26) Integer rows,
                                 @NotNull @Min(1) @Max(40) Integer seatsPerRow,
                                 @DecimalMin("0.5") @DecimalMax("10") BigDecimal priceMultiplier,
                                 List<Integer> aisles) {}
    /** Either give sections (front to back), or just rows + seatsPerRow (+ aisles) for a simple grid. */
    public record HallRequest(@NotBlank @Size(max = 60) String name,
                              @Min(1) @Max(26) Integer rows,
                              @Min(1) @Max(40) Integer seatsPerRow,
                              @NotNull Long theaterId,
                              List<Integer> aisles,
                              @jakarta.validation.Valid List<SectionRequest> sections) {}
    public record HallResponse(Long id, String name, long capacity, Long theaterId, String theaterName, String city) {}
    public record ShowtimeRequest(@NotNull Long movieId, @NotNull Long hallId, @NotNull LocalDateTime startTime,
                                  @NotNull @DecimalMin("0.00") BigDecimal price) {}
    public record ShowtimeResponse(Long id, Long movieId, String movieTitle, Long hallId, String hallName,
                                   LocalDateTime startTime, LocalDateTime endTime, BigDecimal price,
                                   String theaterName, String city) {}
    public record SeatDto(Long id, String row, Integer number, boolean available,
                          String category, BigDecimal price, boolean aisleAfter) {}
    public record SeatMapResponse(ShowtimeResponse showtime, List<SeatDto> seats) {}

    // ---- reservations
    public record ReservationRequest(@NotNull Long showtimeId,
                                     @NotEmpty @Size(max = 10, message = "You can book at most 10 seats at once") List<Long> seatIds) {}
    public record PaymentRequest(@NotBlank @Pattern(regexp = "CARD|UPI|NETBANKING|FAIL",
            message = "must be CARD, UPI or NETBANKING") String method) {}
    public record ReservationResponse(Long id, Long showtimeId, String movieTitle, String hallName,
                                      LocalDateTime startTime, ReservationStatus status, BigDecimal totalPrice,
                                      List<String> seats, LocalDateTime createdAt, LocalDateTime expiresAt,
                                      String paymentRef, String userEmail, boolean cancellable,
                                      String theaterName, String city) {}

    // ---- reports
    public record ShowtimeReport(Long showtimeId, String movieTitle, String hallName, LocalDateTime startTime,
                                 long capacity, long seatsSold, double occupancyPercent, BigDecimal revenue) {}
    public record MovieReport(Long movieId, String title, long seatsSold, BigDecimal revenue) {}
    public record SummaryReport(long confirmedReservations, long cancelledReservations, long showtimes,
                                long seatsSold, long totalCapacity, double occupancyPercent, BigDecimal revenue) {}
}
