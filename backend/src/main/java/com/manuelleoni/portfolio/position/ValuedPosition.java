package com.manuelleoni.portfolio.position;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A {@link Position} together with its valuation at the latest known market price.
 *
 * <p>The valuation fields are {@code null} when no price has been recorded for an open position,
 * so clients can tell "not priced" apart from "worth zero".
 *
 * @param lastPrice            latest recorded price, or {@code null} if none
 * @param priceDate            day of {@code lastPrice}, or {@code null} if none
 * @param marketValue          {@code quantity * lastPrice}; zero for a closed position
 * @param unrealizedPnl        {@code marketValue - costBasis}; zero for a closed position
 * @param unrealizedPnlPercent {@code unrealizedPnl / costBasis * 100}; {@code null} for a closed
 *                             or unpriced position
 */
public record ValuedPosition(
        String symbol,
        BigDecimal quantity,
        BigDecimal averageCost,
        BigDecimal costBasis,
        BigDecimal realizedPnl,
        BigDecimal lastPrice,
        LocalDate priceDate,
        BigDecimal marketValue,
        BigDecimal unrealizedPnl,
        BigDecimal unrealizedPnlPercent) {

    public boolean isClosed() {
        return quantity.signum() == 0;
    }

    public boolean isPriced() {
        return marketValue != null;
    }
}
