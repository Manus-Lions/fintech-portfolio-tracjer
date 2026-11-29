package com.manuelleoni.portfolio.position;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.manuelleoni.portfolio.common.BusinessRuleException;

/** Thrown when a sell exceeds the quantity held at that point in the trade history. */
public class InsufficientQuantityException extends BusinessRuleException {

    public InsufficientQuantityException(String symbol, LocalDate date, BigDecimal requested, BigDecimal held) {
        super("Cannot sell %s %s on %s: only %s held at that date"
                .formatted(requested.stripTrailingZeros().toPlainString(), symbol, date,
                        held.stripTrailingZeros().toPlainString()));
    }
}
