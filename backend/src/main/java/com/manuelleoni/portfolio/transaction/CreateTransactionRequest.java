package com.manuelleoni.portfolio.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;

public record CreateTransactionRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9.\\-]{1,20}", message = "must be a ticker of up to 20 characters")
        String symbol,
        @NotNull TransactionType type,
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 6)
        BigDecimal quantity,
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 6)
        BigDecimal price,
        @DecimalMin(value = "0") @Digits(integer = 13, fraction = 6)
        BigDecimal fee,
        @NotNull @PastOrPresent
        LocalDate tradeDate) {
}
