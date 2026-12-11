package com.manuelleoni.portfolio.valuation;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Performance of a portfolio over a date range, from the close of the day before {@code from} to
 * the close of {@code to}.
 *
 * @param from                      first day of the range, inclusive
 * @param to                        last day of the range, inclusive
 * @param startValue                market value at the close of the day before {@code from}
 * @param endValue                  market value at the close of {@code to}
 * @param netCashFlow               net capital put in during the range (buys minus sells, fees
 *                                  included), negative when more was taken out
 * @param gain                      {@code endValue - startValue - netCashFlow}: the absolute
 *                                  profit or loss, cash flows excluded
 * @param timeWeightedReturnPercent time-weighted return over the range, e.g. {@code 12.3457} for
 *                                  12.3457 %; it ignores the size and timing of cash flows
 * @param annualizedReturnPercent   the time-weighted return expressed per year, or {@code null} for
 *                                  ranges shorter than a year, which are never annualized
 */
public record Performance(
        LocalDate from,
        LocalDate to,
        BigDecimal startValue,
        BigDecimal endValue,
        BigDecimal netCashFlow,
        BigDecimal gain,
        BigDecimal timeWeightedReturnPercent,
        BigDecimal annualizedReturnPercent) {
}
