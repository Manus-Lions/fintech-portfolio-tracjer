package com.manuelleoni.portfolio.valuation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class PerformanceCalculatorTest {

    private static final LocalDate BASE = LocalDate.of(2026, 1, 9);

    private final PerformanceCalculator calculator = new PerformanceCalculator();

    @Test
    void chainsTheDailyReturnsOfAPortfolioWithoutCashFlows() {
        // +10 % then -10 %: the chained return is -1 %, not zero.
        Performance performance = calculator.calculate(history(
                point(0, "1000", "0"),
                point(1, "1100", "0"),
                point(2, "990", "0")));

        assertThat(performance.from()).isEqualTo(BASE.plusDays(1));
        assertThat(performance.to()).isEqualTo(BASE.plusDays(2));
        assertThat(performance.startValue()).isEqualByComparingTo("1000");
        assertThat(performance.endValue()).isEqualByComparingTo("990");
        assertThat(performance.netCashFlow()).isEqualByComparingTo("0");
        assertThat(performance.gain()).isEqualByComparingTo("-10");
        assertThat(performance.timeWeightedReturnPercent()).isEqualTo(new BigDecimal("-1.0000"));
    }

    @Test
    void ignoresTheSizeAndTimingOfCashFlows() {
        // +10 %, then the capital is doubled at the closing price, then +10 % on the larger amount.
        Performance performance = calculator.calculate(history(
                point(0, "1000", "0"),
                point(1, "1100", "0"),
                point(2, "2200", "1100"),
                point(3, "2420", "0")));

        assertThat(performance.timeWeightedReturnPercent()).isEqualTo(new BigDecimal("21.0000"));
        assertThat(performance.netCashFlow()).isEqualByComparingTo("1100");
        // 2420 - 1000 - 1100: the second 10 % was earned on twice the capital.
        assertThat(performance.gain()).isEqualByComparingTo("320");
    }

    @Test
    void treatsAnInflowAsCapitalAtWorkFromTheStartOfItsDay() {
        // First buy: 10 units at 100 plus a fee of 5, valued at 100 on the day, then at 110.
        Performance performance = calculator.calculate(history(
                point(0, "0", "0"),
                point(1, "1000", "1005"),
                point(2, "1100", "0")));

        // (1000 / 1005) * 1.1 - 1: the fee is a loss of the first day.
        assertThat(performance.timeWeightedReturnPercent()).isEqualTo(new BigDecimal("9.4527"));
        assertThat(performance.gain()).isEqualByComparingTo("95");
    }

    @Test
    void treatsAnOutflowAsLeavingAtTheEndOfItsDay() {
        // 10 units closed at 110, then 4 sold at 120 with a fee of 2 and 6 left valued at 120.
        Performance performance = calculator.calculate(history(
                point(0, "1100", "0"),
                point(1, "720", "-478")));

        // All 10 units gained 10 before the sale, minus the fee: 98 on 1100.
        assertThat(performance.timeWeightedReturnPercent()).isEqualTo(new BigDecimal("8.9091"));
        assertThat(performance.gain()).isEqualByComparingTo("98");
    }

    @Test
    void doesNotDiluteTheReturnWithDaysWithoutCapitalAtWork() {
        // Everything sold at 115 on the first day, nothing held afterwards.
        Performance performance = calculator.calculate(history(
                point(0, "1100", "0"),
                point(1, "0", "-1150"),
                point(2, "0", "0"),
                point(3, "0", "0")));

        assertThat(performance.timeWeightedReturnPercent()).isEqualTo(new BigDecimal("4.5455"));
        assertThat(performance.endValue()).isEqualByComparingTo("0");
        assertThat(performance.gain()).isEqualByComparingTo("50");
    }

    @Test
    void keepsTheGainOfASameDayRoundTripOutOfTheReturn() {
        // Bought and sold on the same day from an empty portfolio, 100 taken out net.
        Performance performance = calculator.calculate(history(
                point(0, "0", "0"),
                point(1, "0", "-100")));

        assertThat(performance.timeWeightedReturnPercent()).isEqualTo(new BigDecimal("0.0000"));
        assertThat(performance.gain()).isEqualByComparingTo("100");
    }

    @Test
    void annualizesRangesOfAtLeastAYear() {
        // 21 % over two years is 10 % per year.
        List<ValuationPoint> twoYears = new ArrayList<>();
        for (int day = 0; day < 730; day++) {
            twoYears.add(point(day, "100", "0"));
        }
        twoYears.add(point(730, "121", "0"));

        Performance performance = calculator.calculate(twoYears);

        assertThat(performance.timeWeightedReturnPercent()).isEqualTo(new BigDecimal("21.0000"));
        assertThat(performance.annualizedReturnPercent()).isEqualTo(new BigDecimal("10.0000"));
    }

    @Test
    void doesNotAnnualizeRangesShorterThanAYear() {
        List<ValuationPoint> almostAYear = new ArrayList<>();
        for (int day = 0; day < 364; day++) {
            almostAYear.add(point(day, "100", "0"));
        }
        almostAYear.add(point(364, "110", "0"));

        Performance performance = calculator.calculate(almostAYear);

        assertThat(performance.timeWeightedReturnPercent()).isEqualTo(new BigDecimal("10.0000"));
        assertThat(performance.annualizedReturnPercent()).isNull();
    }

    @Test
    void rejectsAHistoryWithoutAnyDayAfterTheBase() {
        assertThatThrownBy(() -> calculator.calculate(history(point(0, "100", "0"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one day");
    }

    private static List<ValuationPoint> history(ValuationPoint... points) {
        return List.of(points);
    }

    /** Point {@code day} days after the base; the net invested capital plays no part here. */
    private static ValuationPoint point(int day, String marketValue, String netCashFlow) {
        return new ValuationPoint(BASE.plusDays(day), new BigDecimal(marketValue), BigDecimal.ZERO,
                new BigDecimal(netCashFlow));
    }
}
