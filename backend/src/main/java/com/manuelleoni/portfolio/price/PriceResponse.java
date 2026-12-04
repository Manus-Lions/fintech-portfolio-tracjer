package com.manuelleoni.portfolio.price;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PriceResponse(String symbol, LocalDate priceDate, BigDecimal price) {

    static PriceResponse from(PriceSnapshot snapshot) {
        return new PriceResponse(snapshot.getSymbol(), snapshot.getPriceDate(), snapshot.getPrice());
    }
}
