package com.manuelleoni.portfolio.valuation;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.manuelleoni.portfolio.common.InvalidRequestException;
import com.manuelleoni.portfolio.position.Trade;
import com.manuelleoni.portfolio.price.PriceService;
import com.manuelleoni.portfolio.transaction.Transaction;
import com.manuelleoni.portfolio.transaction.TransactionService;

@Service
public class ValuationService {

    /** Upper bound of a range, about ten years of daily points, to keep responses reasonable. */
    static final long MAX_DAYS = 3_660;

    private final TransactionService transactions;
    private final PriceService prices;
    private final ValuationHistoryCalculator calculator;
    private final Clock clock;

    public ValuationService(TransactionService transactions, PriceService prices,
                            ValuationHistoryCalculator calculator, Clock clock) {
        this.transactions = transactions;
        this.prices = prices;
        this.calculator = calculator;
        this.clock = clock;
    }

    /**
     * Daily value of a portfolio from {@code from} to {@code to}, both inclusive.
     *
     * @param from first day, or {@code null} for the first trade date (an empty portfolio then has
     *             no history)
     * @param to   last day, or {@code null} for today
     */
    @Transactional(readOnly = true)
    public List<ValuationPoint> history(UUID portfolioId, LocalDate from, LocalDate to) {
        List<Trade> trades = transactions.list(portfolioId).stream().map(Transaction::toTrade).toList();
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start;
        if (from != null) {
            start = from;
        } else if (trades.isEmpty()) {
            return List.of();
        } else {
            // The list is chronological; a range ending before the first trade starts where it ends.
            LocalDate firstTrade = trades.getFirst().tradeDate();
            start = firstTrade.isAfter(end) ? end : firstTrade;
        }

        if (start.isAfter(end)) {
            throw new InvalidRequestException("from (%s) must not be after to (%s)".formatted(start, end));
        }
        if (ChronoUnit.DAYS.between(start, end) >= MAX_DAYS) {
            throw new InvalidRequestException(
                    "The range from %s to %s exceeds %d days".formatted(start, end, MAX_DAYS));
        }

        List<String> symbols = trades.stream().map(Trade::symbol).distinct().toList();
        return calculator.calculate(trades, prices.quotesUpTo(symbols, end), start, end);
    }
}
