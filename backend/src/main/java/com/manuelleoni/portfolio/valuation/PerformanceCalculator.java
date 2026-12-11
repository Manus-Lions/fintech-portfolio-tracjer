package com.manuelleoni.portfolio.valuation;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Computes the time-weighted return of a portfolio from its daily valuation history.
 *
 * <p>The range is split into daily sub-periods, whose returns are chained:
 * {@code TWR = (1 + r1) * (1 + r2) * ... * (1 + rn) - 1}. Each daily return is
 *
 * <pre>
 *   r = (V - Vprev - CF) / (Vprev + max(CF, 0))
 * </pre>
 *
 * <p>where {@code V} is the market value at the close of the day, {@code Vprev} the one of the day
 * before and {@code CF} the net cash flow of the day. A net inflow is assumed to arrive at the start
 * of the day, so it is part of the capital at work and a buy marked at a different closing price
 * (or paying a fee) moves the return on that very day. A net outflow is assumed to leave at the end
 * of the day, so a sell at a price above the previous close counts as a gain of that day.
 *
 * <p>A day with no capital at work (nothing held at the previous close and no net inflow) has a
 * return of zero, so periods with an empty portfolio do not dilute the result. The only gain this
 * ignores is that of a same-day round trip started from an empty portfolio, whose capital at work
 * cannot be told from the net cash flow of the day.
 *
 * <p>A return is annualized as {@code (1 + TWR) ^ (365 / days) - 1}, only for ranges of at least
 * 365 days: annualizing a shorter range would extrapolate a result that was not achieved.
 *
 * <p>The class is pure so it can be unit tested in isolation.
 */
public class PerformanceCalculator {

    private static final int AMOUNT_SCALE = 6;
    /** Scale of percentages, aligned with the position valuator. */
    private static final int PERCENT_SCALE = 4;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;
    private static final MathContext PRECISION = MathContext.DECIMAL128;
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final int DAYS_PER_YEAR = 365;

    /**
     * @param history daily valuation points in chronological order, one per day: the first one is
     *                the close of the day before the range (the base), the others the days of the
     *                range
     * @return the performance from the day after the base to the last point
     * @throws IllegalArgumentException if the history has fewer than two points
     */
    public Performance calculate(List<ValuationPoint> history) {
        if (history.size() < 2) {
            throw new IllegalArgumentException("The history needs a base point and at least one day");
        }

        ValuationPoint base = history.getFirst();
        ValuationPoint last = history.getLast();
        BigDecimal growth = BigDecimal.ONE;
        BigDecimal netCashFlow = BigDecimal.ZERO;

        ValuationPoint previous = base;
        for (ValuationPoint point : history.subList(1, history.size())) {
            growth = growth.multiply(dailyGrowth(previous, point), PRECISION);
            netCashFlow = netCashFlow.add(point.netCashFlow());
            previous = point;
        }

        BigDecimal twr = growth.subtract(BigDecimal.ONE);
        BigDecimal gain = last.marketValue().subtract(base.marketValue()).subtract(netCashFlow);
        long days = ChronoUnit.DAYS.between(base.date(), last.date());

        return new Performance(
                history.get(1).date(),
                last.date(),
                base.marketValue().setScale(AMOUNT_SCALE, ROUNDING),
                last.marketValue().setScale(AMOUNT_SCALE, ROUNDING),
                netCashFlow.setScale(AMOUNT_SCALE, ROUNDING),
                gain.setScale(AMOUNT_SCALE, ROUNDING),
                percent(twr),
                days >= DAYS_PER_YEAR ? percent(annualize(growth, days)) : null);
    }

    /** {@code 1 + r} for one day, never negative since market values are never negative. */
    private static BigDecimal dailyGrowth(ValuationPoint previous, ValuationPoint point) {
        BigDecimal flow = point.netCashFlow();
        BigDecimal capitalAtWork = previous.marketValue().add(flow.max(BigDecimal.ZERO));
        if (capitalAtWork.signum() <= 0) {
            return BigDecimal.ONE;
        }
        BigDecimal change = point.marketValue().subtract(previous.marketValue()).subtract(flow);
        return BigDecimal.ONE.add(change.divide(capitalAtWork, PRECISION));
    }

    private static BigDecimal annualize(BigDecimal growth, long days) {
        // BigDecimal has no fractional power; a double keeps far more precision than the 4 decimals
        // returned.
        double perYear = Math.pow(growth.doubleValue(), (double) DAYS_PER_YEAR / days);
        return BigDecimal.valueOf(perYear).subtract(BigDecimal.ONE);
    }

    private static BigDecimal percent(BigDecimal ratio) {
        return ratio.multiply(ONE_HUNDRED).setScale(PERCENT_SCALE, ROUNDING);
    }
}
