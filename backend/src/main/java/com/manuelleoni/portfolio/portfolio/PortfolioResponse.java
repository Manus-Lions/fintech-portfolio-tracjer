package com.manuelleoni.portfolio.portfolio;

import java.time.Instant;
import java.util.UUID;

public record PortfolioResponse(UUID id, String name, String baseCurrency, Instant createdAt) {

    static PortfolioResponse from(Portfolio portfolio) {
        return new PortfolioResponse(
                portfolio.getId(), portfolio.getName(), portfolio.getBaseCurrency(), portfolio.getCreatedAt());
    }
}
