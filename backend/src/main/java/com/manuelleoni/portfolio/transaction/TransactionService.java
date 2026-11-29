package com.manuelleoni.portfolio.transaction;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.manuelleoni.portfolio.portfolio.PortfolioService;
import com.manuelleoni.portfolio.position.Position;
import com.manuelleoni.portfolio.position.PositionCalculator;
import com.manuelleoni.portfolio.position.Trade;

@Service
public class TransactionService {

    private final TransactionRepository transactions;
    private final PortfolioService portfolios;
    private final PositionCalculator calculator;

    public TransactionService(TransactionRepository transactions, PortfolioService portfolios,
                              PositionCalculator calculator) {
        this.transactions = transactions;
        this.portfolios = portfolios;
        this.calculator = calculator;
    }

    /**
     * Records a trade after checking that the whole history stays consistent: replaying all trades,
     * new one included, must never sell more than is held.
     */
    @Transactional
    public Transaction record(UUID portfolioId, CreateTransactionRequest request) {
        portfolios.get(portfolioId);

        Transaction transaction = new Transaction(
                portfolioId,
                request.symbol().trim().toUpperCase(Locale.ROOT),
                request.type(),
                request.quantity(),
                request.price(),
                request.fee() == null ? BigDecimal.ZERO : request.fee(),
                request.tradeDate());

        List<Trade> history = new ArrayList<>(tradesOf(portfolioId));
        history.add(transaction.toTrade());
        calculator.calculate(history);

        return transactions.save(transaction);
    }

    @Transactional(readOnly = true)
    public List<Transaction> list(UUID portfolioId) {
        portfolios.get(portfolioId);
        return transactions.findByPortfolioIdOrderByTradeDateAscRecordedAtAsc(portfolioId);
    }

    @Transactional(readOnly = true)
    public List<Position> positions(UUID portfolioId) {
        portfolios.get(portfolioId);
        return calculator.calculate(tradesOf(portfolioId));
    }

    private List<Trade> tradesOf(UUID portfolioId) {
        return transactions.findByPortfolioIdOrderByTradeDateAscRecordedAtAsc(portfolioId).stream()
                .map(Transaction::toTrade)
                .toList();
    }
}
