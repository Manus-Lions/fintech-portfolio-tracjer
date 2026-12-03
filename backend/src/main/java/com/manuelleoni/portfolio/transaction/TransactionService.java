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
import com.manuelleoni.portfolio.position.PositionValuator;
import com.manuelleoni.portfolio.position.Trade;
import com.manuelleoni.portfolio.position.ValuedPosition;
import com.manuelleoni.portfolio.price.PriceService;

@Service
public class TransactionService {

    private final TransactionRepository transactions;
    private final PortfolioService portfolios;
    private final PositionCalculator calculator;
    private final PositionValuator valuator;
    private final PriceService prices;

    public TransactionService(TransactionRepository transactions, PortfolioService portfolios,
                              PositionCalculator calculator, PositionValuator valuator, PriceService prices) {
        this.transactions = transactions;
        this.portfolios = portfolios;
        this.calculator = calculator;
        this.valuator = valuator;
        this.prices = prices;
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

    /** Current positions, valued at the latest recorded price of each symbol. */
    @Transactional(readOnly = true)
    public List<ValuedPosition> positions(UUID portfolioId) {
        portfolios.get(portfolioId);
        List<Position> positions = calculator.calculate(tradesOf(portfolioId));
        List<String> symbols = positions.stream().map(Position::symbol).toList();
        return valuator.value(positions, prices.latestQuotes(symbols));
    }

    private List<Trade> tradesOf(UUID portfolioId) {
        return transactions.findByPortfolioIdOrderByTradeDateAscRecordedAtAsc(portfolioId).stream()
                .map(Transaction::toTrade)
                .toList();
    }
}
