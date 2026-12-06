package com.manuelleoni.portfolio.valuation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.manuelleoni.portfolio.position.PriceQuote;
import com.manuelleoni.portfolio.position.Trade;
import com.manuelleoni.portfolio.transaction.TransactionType;

class ValuationHistoryCalculatorTest {

    private static final LocalDate JAN_10 = LocalDate.of(2026, 1, 10);

    private final ValuationHistoryCalculator calculator = new ValuationHistoryCalculator();

    @Test
    void returnsOnePointPerDayAndCarriesTheLatestPriceForward() {
        List<Trade> trades = List.of(buy("AAPL", "10", "100", "5", JAN_10));
        Map<String, List<PriceQuote>> prices = Map.of("AAPL", List.of(quote("110", JAN_10.plusDays(1))));

        List<ValuationPoint> points = calculator.calculate(trades, prices, JAN_10, JAN_10.plusDays(3));

        assertThat(points).extracting(ValuationPoint::date)
                .containsExactly(JAN_10, JAN_10.plusDays(1), JAN_10.plusDays(2), JAN_10.plusDays(3));
        // Day of the buy: priced at the trade price, the buy cost and fee are the cash flow.
        assertPoint(points.get(0), "1000", "1005", "1005");
        assertPoint(points.get(1), "1100", "1005", "0");
        // No price on the following days: the last one is carried forward.
        assertPoint(points.get(2), "1100", "1005", "0");
        assertPoint(points.get(3), "1100", "1005", "0");
    }

    @Test
    void prefersTheRecordedPriceOverATradePriceOfTheSameDay() {
        List<Trade> trades = List.of(buy("AAPL", "10", "100", "0", JAN_10));
        Map<String, List<PriceQuote>> prices = Map.of("AAPL", List.of(quote("105", JAN_10)));

        List<ValuationPoint> points = calculator.calculate(trades, prices, JAN_10, JAN_10);

        assertPoint(points.get(0), "1050", "1000", "1000");
    }

    @Test
    void usesTheMostRecentObservationWhetherTradeOrRecordedPrice() {
        // Recorded price on the 11th, then a sell executed at a higher price on the 12th.
        List<Trade> trades = List.of(
                buy("AAPL", "10", "100", "5", JAN_10),
                sell("AAPL", "4", "120", "2", JAN_10.plusDays(2)));
        Map<String, List<PriceQuote>> prices = Map.of("AAPL", List.of(quote("110", JAN_10.plusDays(1))));

        List<ValuationPoint> points = calculator.calculate(trades, prices, JAN_10.plusDays(1), JAN_10.plusDays(2));

        assertPoint(points.get(0), "1100", "1005", "0");
        // Sell proceeds 4 * 120 - 2 = 478 leave the portfolio; 6 units valued at 120.
        assertPoint(points.get(1), "720", "527", "-478");
    }

    @Test
    void valuesAClosedPositionAtZeroAndCanTakeOutMoreThanWasPutIn() {
        List<Trade> trades = List.of(
                buy("ENI", "10", "12", "0", JAN_10),
                sell("ENI", "10", "15", "0", JAN_10.plusDays(1)));
        Map<String, List<PriceQuote>> prices = Map.of("ENI", List.of(quote("20", JAN_10.plusDays(2))));

        List<ValuationPoint> points = calculator.calculate(trades, prices, JAN_10, JAN_10.plusDays(2));

        assertPoint(points.get(0), "120", "120", "120");
        assertPoint(points.get(1), "0", "-30", "-150");
        // A later price of a symbol no longer held changes nothing.
        assertPoint(points.get(2), "0", "-30", "0");
    }

    @Test
    void countsEarlierTradesInTheStartingStateButNotInTheFirstCashFlow() {
        List<Trade> trades = List.of(
                buy("AAPL", "10", "100", "5", JAN_10),
                buy("AAPL", "5", "110", "0", JAN_10.plusDays(5)));

        List<ValuationPoint> points = calculator.calculate(trades, Map.of(), JAN_10.plusDays(5), JAN_10.plusDays(5));

        // 15 units at the latest trade price; 1005 + 550 invested, of which only 550 on this day.
        assertPoint(points.get(0), "1650", "1555", "550");
    }

    @Test
    void valuesDaysBeforeTheFirstTradeAtZero() {
        List<Trade> trades = List.of(buy("AAPL", "1", "100", "0", JAN_10));

        List<ValuationPoint> points = calculator.calculate(trades, Map.of(), JAN_10.minusDays(1), JAN_10);

        assertPoint(points.get(0), "0", "0", "0");
        assertPoint(points.get(1), "100", "100", "100");
    }

    @Test
    void sumsAllSymbolsAndAppliesSameDayTradesInRecordingOrder() {
        Instant first = Instant.parse("2026-01-10T09:00:00Z");
        Instant second = first.plusSeconds(60);
        // Given out of order on purpose: the recording time decides which trade price is the latest.
        List<Trade> trades = List.of(
                trade("AAPL", TransactionType.BUY, "1", "102", "0", JAN_10, second),
                trade("AAPL", TransactionType.BUY, "1", "98", "0", JAN_10, first),
                buy("ENI", "10", "12", "1", JAN_10));

        List<ValuationPoint> points = calculator.calculate(trades, Map.of(), JAN_10, JAN_10);

        // AAPL 2 * 102 + ENI 10 * 12 = 324; invested 98 + 102 + 121 = 321
        assertPoint(points.get(0), "324", "321", "321");
    }

    @Test
    void returnsAmountsWithSixDecimals() {
        List<Trade> trades = List.of(buy("AAPL", "3", "33.3333333", "0", JAN_10));

        ValuationPoint point = calculator.calculate(trades, Map.of(), JAN_10, JAN_10).getFirst();

        assertThat(point.marketValue()).isEqualTo(new BigDecimal("100.000000"));
        assertThat(point.netInvested()).isEqualTo(new BigDecimal("100.000000"));
        assertThat(point.netCashFlow()).isEqualTo(new BigDecimal("100.000000"));
    }

    @Test
    void rejectsARangeThatEndsBeforeItStarts() {
        assertThatThrownBy(() -> calculator.calculate(List.of(), Map.of(), JAN_10, JAN_10.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be after");
    }

    private static void assertPoint(ValuationPoint point, String marketValue, String netInvested,
                                    String netCashFlow) {
        assertThat(point.marketValue()).as("marketValue on %s", point.date()).isEqualByComparingTo(marketValue);
        assertThat(point.netInvested()).as("netInvested on %s", point.date()).isEqualByComparingTo(netInvested);
        assertThat(point.netCashFlow()).as("netCashFlow on %s", point.date()).isEqualByComparingTo(netCashFlow);
    }

    private static PriceQuote quote(String price, LocalDate date) {
        return new PriceQuote(new BigDecimal(price), date);
    }

    private static Trade buy(String symbol, String quantity, String price, String fee, LocalDate date) {
        return trade(symbol, TransactionType.BUY, quantity, price, fee, date, startOf(date));
    }

    private static Trade sell(String symbol, String quantity, String price, String fee, LocalDate date) {
        return trade(symbol, TransactionType.SELL, quantity, price, fee, date, startOf(date));
    }

    private static Trade trade(String symbol, TransactionType type, String quantity, String price, String fee,
                               LocalDate date, Instant recordedAt) {
        return new Trade(symbol, type, new BigDecimal(quantity), new BigDecimal(price), new BigDecimal(fee),
                date, recordedAt);
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay().toInstant(ZoneOffset.UTC);
    }
}
