package com.cinema.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Hibernate's ddl-auto=update never drops old constraints. Before theaters existed, halls.name was UNIQUE on its own,
 * which would stop two theaters from both having a "Screen 1". Drop that single-column index if it is still there.
 * (Real projects would use Flyway; this keeps the demo setup simple.) Safe to run on every start.
 */
@Component
@Order(1)
public class SchemaMigration implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(SchemaMigration.class);
    private final JdbcTemplate jdbc;

    public SchemaMigration(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public void run(String... args) {
        try {
            List<String> indexes = jdbc.queryForList("""
                    SELECT INDEX_NAME FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'halls'
                      AND NON_UNIQUE = 0 AND INDEX_NAME <> 'PRIMARY'
                    GROUP BY INDEX_NAME
                    HAVING COUNT(*) = 1 AND MAX(COLUMN_NAME) = 'name'
                    """, String.class);
            for (String idx : indexes) {
                jdbc.execute("ALTER TABLE halls DROP INDEX `" + idx + "`");
                log.info("Dropped old unique index {} on halls.name", idx);
            }
        } catch (Exception e) {
            log.debug("Schema migration skipped: {}", e.getMessage());   // e.g. H2 in tests, or a fresh database
        }
        try {
            // Seats booked before per-seat pricing existed: price them at the showtime's base price.
            int n = jdbc.update("""
                    UPDATE reservation_seats rs JOIN showtimes s ON rs.showtime_id = s.id
                    SET rs.price = s.price WHERE rs.price IS NULL
                    """);
            if (n > 0) log.info("Back-filled price on {} existing booked seat(s)", n);
        } catch (Exception e) {
            log.debug("Price back-fill skipped: {}", e.getMessage());
        }
    }
}
