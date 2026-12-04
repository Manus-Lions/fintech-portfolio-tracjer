package com.manuelleoni.portfolio.price;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.manuelleoni.portfolio.support.PostgresIntegrationTest;

/**
 * Checks the price snapshot table on PostgreSQL: the constraints that keep one positive price per
 * symbol and day, and the "latest price per symbol" query used to value positions.
 */
@PostgresIntegrationTest
class PricePersistencePostgresIT {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PriceSnapshotRepository snapshots;

    @Test
    void findsTheLatestSnapshotOfEachSymbolAndSkipsSymbolsNeverPriced() {
        String first = randomSymbol();
        String second = randomSymbol();
        snapshots.save(snapshot(first, "2026-03-01", "10"));
        snapshots.save(snapshot(first, "2026-03-03", "12"));
        snapshots.save(snapshot(first, "2026-03-02", "11"));
        snapshots.save(snapshot(second, "2026-02-27", "50"));

        List<PriceSnapshot> latest = snapshots.findLatestBySymbolIn(List.of(first, second, randomSymbol()));

        assertThat(latest)
                .extracting(PriceSnapshot::getSymbol, PriceSnapshot::getPriceDate)
                .containsExactlyInAnyOrder(
                        tuple(first, LocalDate.parse("2026-03-03")),
                        tuple(second, LocalDate.parse("2026-02-27")));
    }

    @Test
    void allowsOnlyOnePricePerSymbolAndDay() {
        String symbol = randomSymbol();
        insert(symbol, "2026-03-01", BigDecimal.TEN);

        assertThatThrownBy(() -> insert(symbol, "2026-03-01", BigDecimal.ONE))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsANonPositivePriceEvenWhenTheApiIsBypassed() {
        assertThatThrownBy(() -> insert(randomSymbol(), "2026-03-01", BigDecimal.ZERO))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static PriceSnapshot snapshot(String symbol, String date, String price) {
        return new PriceSnapshot(symbol, LocalDate.parse(date), new BigDecimal(price));
    }

    private void insert(String symbol, String date, BigDecimal price) {
        jdbc.update("""
                INSERT INTO price_snapshot (id, symbol, price_date, price, recorded_at)
                VALUES (?, ?, ?, ?, now())
                """, UUID.randomUUID(), symbol, LocalDate.parse(date), price);
    }

    private static String randomSymbol() {
        return "P" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase(Locale.ROOT);
    }
}
