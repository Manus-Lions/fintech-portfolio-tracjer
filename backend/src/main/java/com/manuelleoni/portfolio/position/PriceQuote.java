package com.manuelleoni.portfolio.position;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Immutable input of the valuation: the most recent known market price of one instrument.
 *
 * @param price     price per unit, in the same currency as the trades
 * @param priceDate day the price refers to
 */
public record PriceQuote(BigDecimal price, LocalDate priceDate) {
}
