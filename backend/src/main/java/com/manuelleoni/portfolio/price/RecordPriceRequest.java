package com.manuelleoni.portfolio.price;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;

public record RecordPriceRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9.\\-]{1,20}", message = "must be a ticker of up to 20 characters")
        String symbol,
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 6)
        BigDecimal price,
        @NotNull @PastOrPresent
        LocalDate priceDate) {
}
