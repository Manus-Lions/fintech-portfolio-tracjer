package com.manuelleoni.portfolio.price;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.manuelleoni.portfolio.position.PriceQuote;

/** The market price of one instrument on one day. At most one snapshot exists per symbol and day. */
@Entity
@Table(name = "price_snapshot")
public class PriceSnapshot {

    @Id
    private UUID id;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(name = "price_date", nullable = false)
    private LocalDate priceDate;

    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal price;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected PriceSnapshot() {
        // required by JPA
    }

    public PriceSnapshot(String symbol, LocalDate priceDate, BigDecimal price) {
        this.id = UUID.randomUUID();
        this.symbol = symbol;
        this.priceDate = priceDate;
        this.price = price;
        this.recordedAt = Instant.now();
    }

    /** Replaces the price of this day, e.g. to correct a typo or record the closing price. */
    void correct(BigDecimal newPrice) {
        this.price = newPrice;
        this.recordedAt = Instant.now();
    }

    public PriceQuote toQuote() {
        return new PriceQuote(price, priceDate);
    }

    public UUID getId() {
        return id;
    }

    public String getSymbol() {
        return symbol;
    }

    public LocalDate getPriceDate() {
        return priceDate;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}
