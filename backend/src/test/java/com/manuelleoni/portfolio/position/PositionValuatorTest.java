package com.manuelleoni.portfolio.position;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class PositionValuatorTest {

    private static final LocalDate PRICE_DATE = LocalDate.of(2026, 3, 31);

    private final PositionValuator valuator = new PositionValuator();

    @Test
    void valuesAnOpenPositionAtTheLatestPrice() {
        // 6 units at an average cost of 100.5 (fees included)
        ValuedPosition aapl = valueOne(open("AAPL", "6", "100.5", "603", "76"), quote("120"));

        assertThat(aapl.lastPrice()).isEqualByComparingTo("120");
        assertThat(aapl.priceDate()).isEqualTo(PRICE_DATE);
        assertThat(aapl.marketValue()).isEqualByComparingTo("720");
        assertThat(aapl.unrealizedPnl()).isEqualByComparingTo("117");
        // 117 / 603 = 19.402985...%
        assertThat(aapl.unrealizedPnlPercent()).isEqualTo(new BigDecimal("19.4030"));
        assertThat(aapl.isPriced()).isTrue();
    }

    @Test
    void reportsAnUnrealizedLossAsNegative() {
        ValuedPosition eni = valueOne(open("ENI", "10", "12", "120", "0"), quote("10.8"));

        assertThat(eni.marketValue()).isEqualByComparingTo("108");
        assertThat(eni.unrealizedPnl()).isEqualByComparingTo("-12");
        assertThat(eni.unrealizedPnlPercent()).isEqualTo(new BigDecimal("-10.0000"));
    }

    @Test
    void carriesOverTheCostFigures() {
        Position position = open("AAPL", "6", "100.5", "603", "76");

        ValuedPosition valued = valueOne(position, quote("120"));

        assertThat(valued.symbol()).isEqualTo("AAPL");
        assertThat(valued.quantity()).isEqualByComparingTo(position.quantity());
        assertThat(valued.averageCost()).isEqualByComparingTo(position.averageCost());
        assertThat(valued.costBasis()).isEqualByComparingTo(position.costBasis());
        assertThat(valued.realizedPnl()).isEqualByComparingTo(position.realizedPnl());
        assertThat(valued.isClosed()).isFalse();
    }

    @Test
    void leavesAnOpenPositionWithoutPriceUnvalued() {
        ValuedPosition msft = valueOne(open("MSFT", "3", "100", "300", "0"), null);

        assertThat(msft.lastPrice()).isNull();
        assertThat(msft.priceDate()).isNull();
        assertThat(msft.marketValue()).isNull();
        assertThat(msft.unrealizedPnl()).isNull();
        assertThat(msft.unrealizedPnlPercent()).isNull();
        assertThat(msft.isPriced()).isFalse();
    }

    @Test
    void valuesAClosedPositionAtZeroWhateverThePrice() {
        Position closed = open("MSFT", "0", "0", "0", "-32");

        for (PriceQuote quote : new PriceQuote[] {quote("95"), null}) {
            ValuedPosition msft = valueOne(closed, quote);

            assertThat(msft.isClosed()).isTrue();
            assertThat(msft.marketValue()).isEqualByComparingTo("0");
            assertThat(msft.unrealizedPnl()).isEqualByComparingTo("0");
            assertThat(msft.unrealizedPnlPercent()).isNull();
            assertThat(msft.realizedPnl()).isEqualByComparingTo("-32");
        }
    }

    @Test
    void roundsAmountsToSixDecimalsHalfEven() {
        // 0.333333 units at 3.0000015 -> 0.99999949999... ; cost 1
        ValuedPosition btc = valueOne(open("BTC", "0.333333", "3", "1", "0"), quote("3.0000015"));

        assertThat(btc.marketValue()).isEqualTo(new BigDecimal("0.999999"));
        assertThat(btc.unrealizedPnl()).isEqualTo(new BigDecimal("-0.000001"));
    }

    @Test
    void matchesQuotesBySymbolAndKeepsThePositionOrder() {
        List<ValuedPosition> valued = valuator.value(
                List.of(open("AAPL", "1", "10", "10", "0"), open("ENI", "2", "5", "10", "0")),
                Map.of("ENI", quote("6"), "TSLA", quote("300")));

        assertThat(valued).extracting(ValuedPosition::symbol).containsExactly("AAPL", "ENI");
        assertThat(valued.get(0).isPriced()).isFalse();
        assertThat(valued.get(1).marketValue()).isEqualByComparingTo("12");
    }

    private ValuedPosition valueOne(Position position, PriceQuote quote) {
        Map<String, PriceQuote> quotes = quote == null ? Map.of() : Map.of(position.symbol(), quote);
        return valuator.value(List.of(position), quotes).getFirst();
    }

    private static Position open(String symbol, String quantity, String averageCost, String costBasis,
                                 String realizedPnl) {
        return new Position(symbol, new BigDecimal(quantity), new BigDecimal(averageCost),
                new BigDecimal(costBasis), new BigDecimal(realizedPnl));
    }

    private static PriceQuote quote(String price) {
        return new PriceQuote(new BigDecimal(price), PRICE_DATE);
    }
}
