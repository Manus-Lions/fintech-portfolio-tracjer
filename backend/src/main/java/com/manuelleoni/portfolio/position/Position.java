package com.manuelleoni.portfolio.position;

import java.math.BigDecimal;

/**
 * Current holding of one instrument, valued with the weighted average cost method.
 *
 * @param quantity     units currently held (zero for a closed position)
 * @param averageCost  cost per unit, fees included; zero for a closed position
 * @param costBasis    total cost of the units currently held
 * @param realizedPnl  profit or loss realized by the sells so far, net of fees
 */
public record Position(
        String symbol,
        BigDecimal quantity,
        BigDecimal averageCost,
        BigDecimal costBasis,
        BigDecimal realizedPnl) {

    public boolean isClosed() {
        return quantity.signum() == 0;
    }
}
