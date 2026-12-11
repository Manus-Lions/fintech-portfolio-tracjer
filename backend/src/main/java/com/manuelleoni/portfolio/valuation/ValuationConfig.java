package com.manuelleoni.portfolio.valuation;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ValuationConfig {

    @Bean
    public ValuationHistoryCalculator valuationHistoryCalculator() {
        return new ValuationHistoryCalculator();
    }

    @Bean
    public PerformanceCalculator performanceCalculator() {
        return new PerformanceCalculator();
    }
}
