package com.manuelleoni.portfolio.position;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.manuelleoni.portfolio.transaction.TransactionType;

/**
 * Immutable input of the position calculation: one executed trade.
 *
 * @param recordedAt used to order trades executed on the same day
 */
public record Trade(
        String symbol,
        TransactionType type,
        BigDecimal quantity,
        BigDecimal price,
        BigDecimal fee,
        LocalDate tradeDate,
        Instant recordedAt) {
}
