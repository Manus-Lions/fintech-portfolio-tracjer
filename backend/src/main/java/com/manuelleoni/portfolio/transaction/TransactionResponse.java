package com.manuelleoni.portfolio.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        String symbol,
        TransactionType type,
        BigDecimal quantity,
        BigDecimal price,
        BigDecimal fee,
        LocalDate tradeDate) {

    static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getSymbol(),
                transaction.getType(),
                transaction.getQuantity(),
                transaction.getPrice(),
                transaction.getFee(),
                transaction.getTradeDate());
    }
}
