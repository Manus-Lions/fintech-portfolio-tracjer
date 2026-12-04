package com.manuelleoni.portfolio.position;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * Values positions at their latest market price.
 *
 * <p>Rules:
 * <ul>
 *   <li>an open position with a quote is worth {@code quantity * price}; its unrealized P&amp;L is
 *       that market value minus the cost basis, which already includes the buy fees;</li>
 *   <li>an open position without a quote is left unvalued (all valuation fields {@code null});</li>
 *   <li>a closed position is worth zero and has no unrealized P&amp;L, whatever the quote.</li>
 * </ul>
 *
 * <p>Like {@link PositionCalculator}, the class is pure so it can be unit tested in isolation.
 */
public class PositionValuator {

    /** Scale of the amounts returned to callers, aligned with {@link PositionCalculator}. */
    private static final int AMOUNT_SCALE = 6;
    /** Scale of percentages, e.g. {@code 12.3457} for 12.3457 %. */
    private static final int PERCENT_SCALE = 4;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    /**
     * @param positions positions computed from the trade history
     * @param quotes    latest quote per symbol; symbols without a quote may be absent
     */
    public List<ValuedPosition> value(List<Position> positions, Map<String, PriceQuote> quotes) {
        return positions.stream()
                .map(position -> value(position, quotes.get(position.symbol())))
                .toList();
    }

    private ValuedPosition value(Position position, PriceQuote quote) {
        BigDecimal lastPrice = quote == null ? null : quote.price();

        if (position.isClosed()) {
            BigDecimal zero = BigDecimal.ZERO.setScale(AMOUNT_SCALE);
            return valued(position, quote, zero, zero, null);
        }
        if (quote == null) {
            return valued(position, null, null, null, null);
        }

        BigDecimal marketValue = position.quantity().multiply(lastPrice);
        BigDecimal unrealizedPnl = marketValue.subtract(position.costBasis());
        // An open position always has a positive cost basis: quantity and prices are positive.
        BigDecimal unrealizedPnlPercent = unrealizedPnl.multiply(ONE_HUNDRED)
                .divide(position.costBasis(), PERCENT_SCALE, ROUNDING);

        return valued(position, quote,
                marketValue.setScale(AMOUNT_SCALE, ROUNDING),
                unrealizedPnl.setScale(AMOUNT_SCALE, ROUNDING),
                unrealizedPnlPercent);
    }

    private static ValuedPosition valued(Position position, PriceQuote quote, BigDecimal marketValue,
                                         BigDecimal unrealizedPnl, BigDecimal unrealizedPnlPercent) {
        return new ValuedPosition(
                position.symbol(),
                position.quantity(),
                position.averageCost(),
                position.costBasis(),
                position.realizedPnl(),
                quote == null ? null : quote.price(),
                quote == null ? null : quote.priceDate(),
                marketValue,
                unrealizedPnl,
                unrealizedPnlPercent);
    }
}
