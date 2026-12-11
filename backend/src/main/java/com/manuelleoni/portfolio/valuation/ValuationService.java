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
    private final ValuationHistoryCalculator historyCalculator;
    private final PerformanceCalculator performanceCalculator;
    private final Clock clock;

    public ValuationService(TransactionService transactions, PriceService prices,
                            ValuationHistoryCalculator historyCalculator,
                            PerformanceCalculator performanceCalculator, Clock clock) {
        this.transactions = transactions;
        this.prices = prices;
        this.historyCalculator = historyCalculator;
        this.performanceCalculator = performanceCalculator;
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
        List<Trade> trades = trades(portfolioId);
        if (from == null && trades.isEmpty()) {
            return List.of();
        }
        LocalDate end = endOf(to);
        LocalDate start = startOf(from, trades, end);
        validate(start, end);
        return valuations(trades, start, end);
    }

    /**
     * Performance of a portfolio from the close of the day before {@code from} to the close of
     * {@code to}.
     *
     * @param from first day, or {@code null} for the first trade date (for an empty portfolio, the
     *             last day of the range, which then has no performance)
     * @param to   last day, or {@code null} for today
     */
    @Transactional(readOnly = true)
    public Performance performance(UUID portfolioId, LocalDate from, LocalDate to) {
        List<Trade> trades = trades(portfolioId);
        LocalDate end = endOf(to);
        LocalDate start = from == null && trades.isEmpty() ? end : startOf(from, trades, end);
        validate(start, end);
        // The day before the range is the base the first daily return is measured against.
        return performanceCalculator.calculate(valuations(trades, start.minusDays(1), end));
    }

    /** The whole trade history, chronological; throws if the portfolio does not exist. */
    private List<Trade> trades(UUID portfolioId) {
        return transactions.list(portfolioId).stream().map(Transaction::toTrade).toList();
    }

    private LocalDate endOf(LocalDate to) {
        return to != null ? to : LocalDate.now(clock);
    }

    /** {@code from}, or else the first trade date; {@code trades} must not be empty without {@code from}. */
    private static LocalDate startOf(LocalDate from, List<Trade> trades, LocalDate end) {
        if (from != null) {
            return from;
        }
        // A range ending before the first trade starts where it ends.
        LocalDate firstTrade = trades.getFirst().tradeDate();
        return firstTrade.isAfter(end) ? end : firstTrade;
    }

    private static void validate(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) {
            throw new InvalidRequestException("from (%s) must not be after to (%s)".formatted(start, end));
        }
        if (ChronoUnit.DAYS.between(start, end) >= MAX_DAYS) {
            throw new InvalidRequestException(
                    "The range from %s to %s exceeds %d days".formatted(start, end, MAX_DAYS));
        }
    }

    private List<ValuationPoint> valuations(List<Trade> trades, LocalDate start, LocalDate end) {
        List<String> symbols = trades.stream().map(Trade::symbol).distinct().toList();
        return historyCalculator.calculate(trades, prices.quotesUpTo(symbols, end), start, end);
    }
}
