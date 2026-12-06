package com.manuelleoni.portfolio.valuation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

import com.manuelleoni.portfolio.position.PriceQuote;
import com.manuelleoni.portfolio.position.Trade;
import com.manuelleoni.portfolio.transaction.TransactionType;

/**
 * Computes the daily value of a portfolio over a date range from its trades and the recorded prices.
 *
 * <p>Rules:
 * <ul>
 *   <li>each day is valued after all of its trades;</li>
 *   <li>a symbol is priced at its most recent <em>observation</em> on or before the day; both
 *       recorded price snapshots and the trades themselves are observations, so a position is always
 *       priced (at worst at the price it was bought). On a day with both, the snapshot wins: it is
 *       the recorded market price, while a trade price is one execution;</li>
 *   <li>a BUY adds {@code quantity * price + fee} to the net invested capital, a SELL removes
 *       {@code quantity * price - fee}; this cash flow is what a time-weighted return must strip
 *       out of the value changes;</li>
 *   <li>trades before the range still count towards the holdings and the net invested capital of
 *       its first day, but not towards that day's cash flow.</li>
 * </ul>
 *
 * <p>The trades are assumed consistent (never selling more than held), which the transaction
 * service guarantees when recording them. The class is pure so it can be unit tested in isolation.
 */
public class ValuationHistoryCalculator {

    /** Scale of the amounts returned to callers, aligned with the position calculator. */
    private static final int AMOUNT_SCALE = 6;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

    private static final Comparator<Trade> CHRONOLOGICAL =
            Comparator.comparing(Trade::tradeDate).thenComparing(Trade::recordedAt);

    /**
     * @param trades the whole trade history of the portfolio, in any order
     * @param prices recorded prices per symbol, in any order; symbols never priced may be absent
     * @param from   first day of the range, inclusive
     * @param to     last day of the range, inclusive
     * @return one point per calendar day from {@code from} to {@code to}
     * @throws IllegalArgumentException if {@code from} is after {@code to}
     */
    public List<ValuationPoint> calculate(List<Trade> trades, Map<String, List<PriceQuote>> prices,
                                          LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("from (%s) must not be after to (%s)".formatted(from, to));
        }

        List<Trade> chronological = trades.stream().sorted(CHRONOLOGICAL).toList();
        Map<String, NavigableMap<LocalDate, BigDecimal>> observations = observations(chronological, prices);

        Map<String, BigDecimal> holdings = new TreeMap<>();
        BigDecimal netInvested = BigDecimal.ZERO;
        int next = 0;

        // Trades before the range only build up the starting state.
        while (next < chronological.size() && chronological.get(next).tradeDate().isBefore(from)) {
            Trade trade = chronological.get(next++);
            apply(trade, holdings);
            netInvested = netInvested.add(cashFlow(trade));
        }

        List<ValuationPoint> points = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            BigDecimal dayFlow = BigDecimal.ZERO;
            while (next < chronological.size() && !chronological.get(next).tradeDate().isAfter(day)) {
                Trade trade = chronological.get(next++);
                apply(trade, holdings);
                dayFlow = dayFlow.add(cashFlow(trade));
            }
            netInvested = netInvested.add(dayFlow);

            points.add(new ValuationPoint(
                    day,
                    marketValue(holdings, observations, day),
                    netInvested.setScale(AMOUNT_SCALE, ROUNDING),
                    dayFlow.setScale(AMOUNT_SCALE, ROUNDING)));
        }
        return points;
    }

    private static Map<String, NavigableMap<LocalDate, BigDecimal>> observations(
            List<Trade> chronological, Map<String, List<PriceQuote>> prices) {
        Map<String, NavigableMap<LocalDate, BigDecimal>> observations = new HashMap<>();
        // In chronological order, the last trade of a day overwrites the earlier ones.
        for (Trade trade : chronological) {
            observations.computeIfAbsent(trade.symbol(), symbol -> new TreeMap<>())
                    .put(trade.tradeDate(), trade.price());
        }
        // Snapshots go last so that they win over a trade price of the same day.
        prices.forEach((symbol, quotes) -> {
            NavigableMap<LocalDate, BigDecimal> bySymbol = observations.computeIfAbsent(symbol, s -> new TreeMap<>());
            quotes.forEach(quote -> bySymbol.put(quote.priceDate(), quote.price()));
        });
        return observations;
    }

    private static void apply(Trade trade, Map<String, BigDecimal> holdings) {
        BigDecimal signed = trade.type() == TransactionType.BUY ? trade.quantity() : trade.quantity().negate();
        BigDecimal quantity = holdings.getOrDefault(trade.symbol(), BigDecimal.ZERO).add(signed);
        if (quantity.signum() == 0) {
            holdings.remove(trade.symbol());
        } else {
            holdings.put(trade.symbol(), quantity);
        }
    }

    private static BigDecimal cashFlow(Trade trade) {
        BigDecimal gross = trade.quantity().multiply(trade.price());
        return trade.type() == TransactionType.BUY
                ? gross.add(trade.fee())
                : gross.subtract(trade.fee()).negate();
    }

    private static BigDecimal marketValue(Map<String, BigDecimal> holdings,
                                          Map<String, NavigableMap<LocalDate, BigDecimal>> observations,
                                          LocalDate day) {
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> holding : holdings.entrySet()) {
            // Never null: a held symbol was bought on or before this day, which is an observation.
            BigDecimal price = observations.get(holding.getKey()).floorEntry(day).getValue();
            total = total.add(holding.getValue().multiply(price));
        }
        return total.setScale(AMOUNT_SCALE, ROUNDING);
    }
}
