package com.manuelleoni.portfolio.position;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.manuelleoni.portfolio.transaction.TransactionType;

/**
 * Computes positions from a trade history using the weighted average cost method.
 *
 * <p>Rules:
 * <ul>
 *   <li>a BUY adds {@code quantity * price + fee} to the cost basis;</li>
 *   <li>a SELL removes {@code quantity * averageCost} from the cost basis and realizes
 *       {@code quantity * price - fee - quantity * averageCost};</li>
 *   <li>trades are replayed in chronological order, so a back-dated sell that would make the
 *       position negative at any point is rejected.</li>
 * </ul>
 *
 * <p>The class is pure (no I/O, no Spring) so the financial rules can be unit tested in isolation.
 */
public class PositionCalculator {

    /** Scale used for intermediate results, high enough to avoid visible rounding drift. */
    private static final int INTERNAL_SCALE = 10;
    /** Scale of the amounts returned to callers. */
    private static final int OUTPUT_SCALE = 6;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

    private static final Comparator<Trade> CHRONOLOGICAL =
            Comparator.comparing(Trade::tradeDate).thenComparing(Trade::recordedAt);

    public List<Position> calculate(List<Trade> trades) {
        Map<String, List<Trade>> bySymbol = trades.stream()
                .collect(Collectors.groupingBy(Trade::symbol, TreeMap::new, Collectors.toList()));

        return bySymbol.entrySet().stream()
                .map(entry -> calculateForSymbol(entry.getKey(), entry.getValue()))
                .toList();
    }

    private Position calculateForSymbol(String symbol, List<Trade> trades) {
        BigDecimal quantity = BigDecimal.ZERO;
        BigDecimal costBasis = BigDecimal.ZERO;
        BigDecimal realizedPnl = BigDecimal.ZERO;

        for (Trade trade : trades.stream().sorted(CHRONOLOGICAL).toList()) {
            BigDecimal gross = trade.quantity().multiply(trade.price());
            if (trade.type() == TransactionType.BUY) {
                quantity = quantity.add(trade.quantity());
                costBasis = costBasis.add(gross).add(trade.fee());
            } else {
                if (trade.quantity().compareTo(quantity) > 0) {
                    throw new InsufficientQuantityException(symbol, trade.tradeDate(), trade.quantity(), quantity);
                }
                BigDecimal averageCost = costBasis.divide(quantity, INTERNAL_SCALE, ROUNDING);
                BigDecimal costOfUnitsSold = averageCost.multiply(trade.quantity());
                realizedPnl = realizedPnl.add(gross.subtract(trade.fee()).subtract(costOfUnitsSold));
                quantity = quantity.subtract(trade.quantity());
                // A fully closed position carries no residual cost, whatever the rounding.
                costBasis = quantity.signum() == 0 ? BigDecimal.ZERO : costBasis.subtract(costOfUnitsSold);
            }
        }

        BigDecimal averageCost = quantity.signum() == 0
                ? BigDecimal.ZERO
                : costBasis.divide(quantity, INTERNAL_SCALE, ROUNDING);

        return new Position(
                symbol,
                quantity.setScale(OUTPUT_SCALE, ROUNDING),
                averageCost.setScale(OUTPUT_SCALE, ROUNDING),
                costBasis.setScale(OUTPUT_SCALE, ROUNDING),
                realizedPnl.setScale(OUTPUT_SCALE, ROUNDING));
    }
}
