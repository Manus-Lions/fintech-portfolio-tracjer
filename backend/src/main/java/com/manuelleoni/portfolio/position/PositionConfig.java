package com.manuelleoni.portfolio.position;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PositionConfig {

    @Bean
    public PositionCalculator positionCalculator() {
        return new PositionCalculator();
    }

    @Bean
    public PositionValuator positionValuator() {
        return new PositionValuator();
    }
}
