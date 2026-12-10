package com.manuelleoni.portfolio.valuation;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Value of a whole portfolio at the end of one day.
 *
 * @param date        the day valued, after all of its trades
 * @param marketValue sum of {@code quantity * price} over the open positions, each priced at its
 *                    most recent observation on or before {@code date}
 * @param netInvested capital put into the portfolio so far: buy costs (fees included) minus sell
 *                    proceeds (net of fees) of every trade up to {@code date}; it can be negative
 *                    once more has been taken out than was put in
 * @param netCashFlow the part of {@code netInvested} that comes from the trades of this day only
 *                    (positive for a net buy, negative for a net sell, zero on days without trades)
 */
public record ValuationPoint(
        LocalDate date,
        BigDecimal marketValue,
        BigDecimal netInvested,
        BigDecimal netCashFlow) {
}
