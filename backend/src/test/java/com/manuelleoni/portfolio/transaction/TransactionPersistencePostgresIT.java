package com.manuelleoni.portfolio.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.manuelleoni.portfolio.portfolio.Portfolio;
import com.manuelleoni.portfolio.portfolio.PortfolioRepository;
import com.manuelleoni.portfolio.support.PostgresIntegrationTest;

/**
 * Checks the persistence layer against the production database engine: things H2 can only
 * approximate, such as the Flyway migrations themselves, {@code NUMERIC} precision, ordering and
 * the check constraints that guard the data even when the application is bypassed.
 */
@PostgresIntegrationTest
class TransactionPersistencePostgresIT {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PortfolioRepository portfolios;

    @Autowired
    private TransactionRepository transactions;

    @Test
    void runsOnPostgresWithEveryMigrationApplied() {
        assertThat(jdbc.queryForObject("SHOW server_version", String.class)).startsWith("17");

        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.info().applied())
                .isNotEmpty()
                .extracting(MigrationInfo::getState)
                .containsOnly(MigrationState.SUCCESS);
    }

    @Test
    void keepsSixDecimalPlacesForQuantitiesPricesAndFees() {
        UUID portfolioId = newPortfolio();
        transactions.save(new Transaction(portfolioId, "BTC", TransactionType.BUY,
                new BigDecimal("0.123456"), new BigDecimal("98765.432109"), new BigDecimal("1.5"),
                LocalDate.of(2026, 3, 1)));

        Transaction stored = transactions.findByPortfolioIdOrderByTradeDateAscRecordedAtAsc(portfolioId).getFirst();

        assertThat(stored.getQuantity()).isEqualByComparingTo("0.123456");
        assertThat(stored.getPrice()).isEqualByComparingTo("98765.432109");
        assertThat(stored.getFee()).isEqualTo(new BigDecimal("1.500000"));
    }

    @Test
    void ordersTransactionsByTradeDateThenByRecordingTime() {
        UUID portfolioId = newPortfolio();
        Instant recordedAt = Instant.parse("2026-04-01T10:00:00Z");
        UUID marchFirst = insert(portfolioId, "2026-03-01", recordedAt);
        UUID january = insert(portfolioId, "2026-01-15", recordedAt.plusSeconds(60));
        UUID marchSecond = insert(portfolioId, "2026-03-01", recordedAt.plusSeconds(120));

        List<UUID> ids = transactions.findByPortfolioIdOrderByTradeDateAscRecordedAtAsc(portfolioId).stream()
                .map(Transaction::getId)
                .toList();

        assertThat(ids).containsExactly(january, marchFirst, marchSecond);
    }

    @ParameterizedTest(name = "rejects type={0} quantity={1} price={2} fee={3}")
    @CsvSource({
            "HOLD, 1, 10, 0",
            "BUY,  0, 10, 0",
            "BUY,  1,  0, 0",
            "SELL, 1, 10, -1",
    })
    void enforcesCheckConstraintsEvenWhenTheApiIsBypassed(String type, BigDecimal quantity, BigDecimal price,
                                                           BigDecimal fee) {
        UUID portfolioId = newPortfolio();

        assertThatThrownBy(() -> insert(portfolioId, type, quantity, price, fee))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsATransactionForAnUnknownPortfolio() {
        assertThatThrownBy(() -> insert(UUID.randomUUID(), "BUY", BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ZERO))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID newPortfolio() {
        return portfolios.save(new Portfolio("Persistence test", "EUR")).getId();
    }

    private UUID insert(UUID portfolioId, String tradeDate, Instant recordedAt) {
        return insert(portfolioId, "BUY", BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ZERO,
                LocalDate.parse(tradeDate), recordedAt);
    }

    private UUID insert(UUID portfolioId, String type, BigDecimal quantity, BigDecimal price, BigDecimal fee) {
        return insert(portfolioId, type, quantity, price, fee, LocalDate.of(2026, 1, 1), Instant.now());
    }

    private UUID insert(UUID portfolioId, String type, BigDecimal quantity, BigDecimal price, BigDecimal fee,
                        LocalDate tradeDate, Instant recordedAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO portfolio_transaction
                    (id, portfolio_id, symbol, type, quantity, price, fee, trade_date, recorded_at)
                VALUES (?, ?, 'TEST', ?, ?, ?, ?, ?, ?)
                """, id, portfolioId, type, quantity, price, fee, tradeDate, Timestamp.from(recordedAt));
        return id;
    }
}
