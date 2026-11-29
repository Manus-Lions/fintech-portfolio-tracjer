package com.manuelleoni.portfolio.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.manuelleoni.portfolio.position.Trade;

/** An executed trade recorded in a portfolio. Transactions are immutable once recorded. */
@Entity
@Table(name = "portfolio_transaction")
public class Transaction {

    @Id
    private UUID id;

    @Column(name = "portfolio_id", nullable = false)
    private UUID portfolioId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private TransactionType type;

    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal price;

    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal fee;

    @Column(name = "trade_date", nullable = false)
    private LocalDate tradeDate;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected Transaction() {
        // required by JPA
    }

    public Transaction(UUID portfolioId, String symbol, TransactionType type, BigDecimal quantity,
                       BigDecimal price, BigDecimal fee, LocalDate tradeDate) {
        this.id = UUID.randomUUID();
        this.portfolioId = portfolioId;
        this.symbol = symbol;
        this.type = type;
        this.quantity = quantity;
        this.price = price;
        this.fee = fee;
        this.tradeDate = tradeDate;
        this.recordedAt = Instant.now();
    }

    public Trade toTrade() {
        return new Trade(symbol, type, quantity, price, fee, tradeDate, recordedAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getPortfolioId() {
        return portfolioId;
    }

    public String getSymbol() {
        return symbol;
    }

    public TransactionType getType() {
        return type;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public LocalDate getTradeDate() {
        return tradeDate;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}
