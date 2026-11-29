package com.manuelleoni.portfolio.position;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.manuelleoni.portfolio.transaction.TransactionType;

class PositionCalculatorTest {

    private final PositionCalculator calculator = new PositionCalculator();
    private long sequence = 0;

    @Test
    void buysAccumulateQuantityAndCostIncludingFees() {
        List<Position> positions = calculator.calculate(List.of(
                buy("AAPL", "10", "100", "5", "2026-01-10"),
                buy("AAPL", "10", "110", "5", "2026-01-20")));

        Position aapl = positions.getFirst();
        assertThat(aapl.quantity()).isEqualByComparingTo("20");
        assertThat(aapl.costBasis()).isEqualByComparingTo("2110");
        assertThat(aapl.averageCost()).isEqualByComparingTo("105.5");
        assertThat(aapl.realizedPnl()).isEqualByComparingTo("0");
    }

    @Test
    void sellRealizesProfitAgainstAverageCostAndKeepsItForRemainingUnits() {
        List<Position> positions = calculator.calculate(List.of(
                buy("AAPL", "10", "100", "5", "2026-01-10"),
                buy("AAPL", "10", "110", "5", "2026-01-20"),
                sell("AAPL", "5", "120", "5", "2026-02-01")));

        Position aapl = positions.getFirst();
        // proceeds 5 * 120 - 5 = 595; cost of units sold 5 * 105.5 = 527.5
        assertThat(aapl.realizedPnl()).isEqualByComparingTo("67.5");
        assertThat(aapl.quantity()).isEqualByComparingTo("15");
        assertThat(aapl.averageCost()).isEqualByComparingTo("105.5");
        assertThat(aapl.costBasis()).isEqualByComparingTo("1582.5");
    }

    @Test
    void closingAPositionLeavesNoResidualCost() {
        List<Position> positions = calculator.calculate(List.of(
                buy("MSFT", "3", "100", "1", "2026-01-10"),
                sell("MSFT", "3", "90", "1", "2026-01-11")));

        Position msft = positions.getFirst();
        // cost 301, proceeds 269: loss of 32
        assertThat(msft.isClosed()).isTrue();
        assertThat(msft.costBasis()).isEqualByComparingTo("0");
        assertThat(msft.averageCost()).isEqualByComparingTo("0");
        assertThat(msft.realizedPnl()).isEqualByComparingTo("-32");
    }

    @Test
    void tradesAreReplayedInChronologicalOrderNotInInsertionOrder() {
        List<Position> positions = calculator.calculate(List.of(
                sell("ENI", "5", "15", "0", "2026-03-01"),
                buy("ENI", "10", "12", "0", "2026-02-01")));

        Position eni = positions.getFirst();
        assertThat(eni.quantity()).isEqualByComparingTo("5");
        assertThat(eni.realizedPnl()).isEqualByComparingTo("15");
    }

    @Test
    void rejectsSellingMoreThanHeldAtThatDate() {
        List<Trade> trades = List.of(
                buy("ENI", "10", "12", "0", "2026-02-01"),
                sell("ENI", "5", "15", "0", "2026-01-15"));

        assertThatThrownBy(() -> calculator.calculate(trades))
                .isInstanceOf(InsufficientQuantityException.class)
                .hasMessageContaining("only 0 held");
    }

    @Test
    void positionsAreGroupedBySymbolAndSortedAlphabetically() {
        List<Position> positions = calculator.calculate(List.of(
                buy("MSFT", "1", "300", "0", "2026-01-10"),
                buy("AAPL", "2", "150", "0", "2026-01-10")));

        assertThat(positions).extracting(Position::symbol).containsExactly("AAPL", "MSFT");
    }

    @Test
    void emptyHistoryProducesNoPositions() {
        assertThat(calculator.calculate(List.of())).isEmpty();
    }

    private Trade buy(String symbol, String quantity, String price, String fee, String date) {
        return trade(symbol, TransactionType.BUY, quantity, price, fee, date);
    }

    private Trade sell(String symbol, String quantity, String price, String fee, String date) {
        return trade(symbol, TransactionType.SELL, quantity, price, fee, date);
    }

    private Trade trade(String symbol, TransactionType type, String quantity, String price, String fee, String date) {
        return new Trade(symbol, type, new BigDecimal(quantity), new BigDecimal(price), new BigDecimal(fee),
                LocalDate.parse(date), Instant.EPOCH.plusSeconds(sequence++));
    }
}
