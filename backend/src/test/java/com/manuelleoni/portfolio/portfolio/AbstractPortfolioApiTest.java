package com.manuelleoni.portfolio.portfolio;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

/**
 * End-to-end tests of the REST API on the real Flyway schema.
 *
 * <p>The same scenarios run against two databases: H2 in PostgreSQL mode for a fast feedback loop
 * ({@link PortfolioApiIntegrationTest}) and a real PostgreSQL started by Testcontainers
 * ({@link PortfolioApiPostgresIT}). Subclasses only choose the Spring test configuration, which
 * must enable {@code MockMvc}.
 */
abstract class AbstractPortfolioApiTest {

    @Autowired
    protected MockMvc mvc;

    @Test
    void createsAPortfolioRecordsTradesAndReturnsPositions() throws Exception {
        String portfolioId = createPortfolio("Long term", "eur");

        recordTrade(portfolioId, """
                {"symbol": "aapl", "type": "BUY", "quantity": 10, "price": 100, "fee": 5, "tradeDate": "2026-01-10"}
                """).andExpect(status().isCreated());
        recordTrade(portfolioId, """
                {"symbol": "AAPL", "type": "SELL", "quantity": 4, "price": 120, "fee": 2, "tradeDate": "2026-02-10"}
                """).andExpect(status().isCreated());

        mvc.perform(get("/api/portfolios/{id}/transactions", portfolioId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].symbol").value("AAPL"));

        // cost 1005 -> average 100.5; sell 4: proceeds 478, cost 402, realized 76
        mvc.perform(get("/api/portfolios/{id}/positions", portfolioId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].symbol").value("AAPL"))
                .andExpect(jsonPath("$[0].quantity").value(6.0))
                .andExpect(jsonPath("$[0].averageCost").value(100.5))
                .andExpect(jsonPath("$[0].realizedPnl").value(76.0))
                .andExpect(jsonPath("$[0].closed").value(false));
    }

    @Test
    void valuesPositionsAtTheLatestPriceOfEachSymbol() throws Exception {
        // Prices are global, so random symbols keep this test independent of the others.
        String priced = randomSymbol();
        String unpriced = randomSymbol();
        String portfolioId = createPortfolio("Valuation", "EUR");
        recordTrade(portfolioId, """
                {"symbol": "%s", "type": "BUY", "quantity": 10, "price": 100, "fee": 5, "tradeDate": "2026-01-10"}
                """.formatted(priced)).andExpect(status().isCreated());
        recordTrade(portfolioId, """
                {"symbol": "%s", "type": "SELL", "quantity": 4, "price": 120, "fee": 2, "tradeDate": "2026-02-10"}
                """.formatted(priced)).andExpect(status().isCreated());
        recordTrade(portfolioId, """
                {"symbol": "%s", "type": "BUY", "quantity": 1, "price": 50, "tradeDate": "2026-01-10"}
                """.formatted(unpriced)).andExpect(status().isCreated());
        recordPrice(priced, "130", "2026-03-31");
        recordPrice(priced, "90", "2026-03-01");

        // 6 units at an average cost of 100.5: cost basis 603, value 6 * 130 = 780, unrealized 177
        // Positions are sorted by symbol.
        int pricedIndex = priced.compareTo(unpriced) < 0 ? 0 : 1;
        String position = "$[%d]".formatted(pricedIndex);
        String other = "$[%d]".formatted(1 - pricedIndex);
        mvc.perform(get("/api/portfolios/{id}/positions", portfolioId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath(position + ".symbol").value(priced))
                .andExpect(jsonPath(position + ".lastPrice").value(130.0))
                .andExpect(jsonPath(position + ".priceDate").value("2026-03-31"))
                .andExpect(jsonPath(position + ".marketValue").value(780.0))
                .andExpect(jsonPath(position + ".unrealizedPnl").value(177.0))
                .andExpect(jsonPath(position + ".unrealizedPnlPercent").value(29.3532))
                .andExpect(jsonPath(position + ".realizedPnl").value(76.0))
                .andExpect(jsonPath(position + ".priced").value(true))
                .andExpect(jsonPath(other + ".symbol").value(unpriced))
                .andExpect(jsonPath(other + ".priced").value(false))
                .andExpect(jsonPath(other + ".marketValue").doesNotExist())
                .andExpect(jsonPath(other + ".costBasis").value(50.0));
    }

    @Test
    void returnsTheDailyValuationHistoryOfAPortfolio() throws Exception {
        String symbol = randomSymbol();
        String portfolioId = createPortfolio("History", "EUR");
        recordTrade(portfolioId, """
                {"symbol": "%s", "type": "BUY", "quantity": 10, "price": 100, "fee": 5, "tradeDate": "2026-01-10"}
                """.formatted(symbol)).andExpect(status().isCreated());
        recordTrade(portfolioId, """
                {"symbol": "%s", "type": "SELL", "quantity": 4, "price": 120, "fee": 2, "tradeDate": "2026-01-12"}
                """.formatted(symbol)).andExpect(status().isCreated());
        recordPrice(symbol, "110", "2026-01-11");

        mvc.perform(get("/api/portfolios/{id}/valuations", portfolioId)
                        .param("from", "2026-01-09")
                        .param("to", "2026-01-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                // before the first trade
                .andExpect(jsonPath("$[0].date").value("2026-01-09"))
                .andExpect(jsonPath("$[0].marketValue").value(0.0))
                .andExpect(jsonPath("$[0].netInvested").value(0.0))
                // buy day: valued at the trade price, cost and fee flow in
                .andExpect(jsonPath("$[1].marketValue").value(1000.0))
                .andExpect(jsonPath("$[1].netInvested").value(1005.0))
                .andExpect(jsonPath("$[1].netCashFlow").value(1005.0))
                // recorded price, no trade
                .andExpect(jsonPath("$[2].marketValue").value(1100.0))
                .andExpect(jsonPath("$[2].netCashFlow").value(0.0))
                // sell day: 6 units at 120, proceeds 4 * 120 - 2 = 478 flow out
                .andExpect(jsonPath("$[3].date").value("2026-01-12"))
                .andExpect(jsonPath("$[3].marketValue").value(720.0))
                .andExpect(jsonPath("$[3].netInvested").value(527.0))
                .andExpect(jsonPath("$[3].netCashFlow").value(-478.0));
    }

    @Test
    void startsTheValuationHistoryAtTheFirstTradeByDefault() throws Exception {
        String portfolioId = createPortfolio("Default range", "EUR");
        recordTrade(portfolioId, """
                {"symbol": "%s", "type": "BUY", "quantity": 1, "price": 10, "tradeDate": "2026-01-10"}
                """.formatted(randomSymbol())).andExpect(status().isCreated());

        mvc.perform(get("/api/portfolios/{id}/valuations", portfolioId).param("to", "2026-01-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].date").value("2026-01-10"))
                .andExpect(jsonPath("$[1].marketValue").value(10.0));

        String empty = createPortfolio("Empty", "EUR");
        mvc.perform(get("/api/portfolios/{id}/valuations", empty))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rejectsAValuationRangeThatEndsBeforeItStarts() throws Exception {
        String portfolioId = createPortfolio("Bad range", "EUR");

        mvc.perform(get("/api/portfolios/{id}/valuations", portfolioId)
                        .param("from", "2026-02-01")
                        .param("to", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));

        mvc.perform(get("/api/portfolios/{id}/valuations", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsTheTimeWeightedReturnOfAPortfolio() throws Exception {
        String symbol = randomSymbol();
        String portfolioId = createPortfolio("Performance", "EUR");
        recordTrade(portfolioId, """
                {"symbol": "%s", "type": "BUY", "quantity": 10, "price": 100, "fee": 5, "tradeDate": "2026-01-10"}
                """.formatted(symbol)).andExpect(status().isCreated());
        recordTrade(portfolioId, """
                {"symbol": "%s", "type": "SELL", "quantity": 4, "price": 120, "fee": 2, "tradeDate": "2026-01-12"}
                """.formatted(symbol)).andExpect(status().isCreated());
        recordPrice(symbol, "110", "2026-01-11");

        // Daily returns: 1000 / 1005 on the buy day, then +10 %, then 98 / 1100 on the sell day.
        mvc.perform(get("/api/portfolios/{id}/performance", portfolioId).param("to", "2026-01-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-01-10"))
                .andExpect(jsonPath("$.to").value("2026-01-12"))
                .andExpect(jsonPath("$.startValue").value(0.0))
                .andExpect(jsonPath("$.endValue").value(720.0))
                .andExpect(jsonPath("$.netCashFlow").value(527.0))
                .andExpect(jsonPath("$.gain").value(193.0))
                .andExpect(jsonPath("$.timeWeightedReturnPercent").value(19.204))
                .andExpect(jsonPath("$.annualizedReturnPercent").doesNotExist());

        // A range starting after the first trade is measured from the close of the day before it.
        mvc.perform(get("/api/portfolios/{id}/performance", portfolioId)
                        .param("from", "2026-01-11")
                        .param("to", "2026-01-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startValue").value(1000.0))
                .andExpect(jsonPath("$.endValue").value(1100.0))
                .andExpect(jsonPath("$.gain").value(100.0))
                .andExpect(jsonPath("$.timeWeightedReturnPercent").value(10.0));
    }

    @Test
    void reportsNoPerformanceForAnEmptyPortfolioAndRejectsBadRanges() throws Exception {
        String empty = createPortfolio("No trades", "EUR");

        mvc.perform(get("/api/portfolios/{id}/performance", empty))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endValue").value(0.0))
                .andExpect(jsonPath("$.timeWeightedReturnPercent").value(0.0));

        mvc.perform(get("/api/portfolios/{id}/performance", empty)
                        .param("from", "2026-02-01")
                        .param("to", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));

        mvc.perform(get("/api/portfolios/{id}/performance", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());
    }

    @Test
    void normalisesTheBaseCurrencyAndExposesTheNewResourceLocation() throws Exception {
        mvc.perform(post("/api/portfolios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Savings", "baseCurrency": "usd"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.baseCurrency").value("USD"));
    }

    @Test
    void rejectsASellThatExceedsTheQuantityHeld() throws Exception {
        String portfolioId = createPortfolio("Trading", "EUR");

        recordTrade(portfolioId, """
                {"symbol": "ENI", "type": "BUY", "quantity": 10, "price": 12, "tradeDate": "2026-02-01"}
                """).andExpect(status().isCreated());

        recordTrade(portfolioId, """
                {"symbol": "ENI", "type": "SELL", "quantity": 11, "price": 13, "tradeDate": "2026-02-02"}
                """)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Business rule violated"));
    }

    @Test
    void rejectsInvalidInputWithFieldErrors() throws Exception {
        String portfolioId = createPortfolio("Validation", "EUR");

        recordTrade(portfolioId, """
                {"symbol": "ENI", "type": "BUY", "quantity": -1, "price": 12, "tradeDate": "2026-02-01"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").exists());
    }

    @Test
    void returnsNotFoundForAnUnknownPortfolio() throws Exception {
        mvc.perform(get("/api/portfolios/{id}", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());
    }

    protected String createPortfolio(String name, String currency) throws Exception {
        String body = mvc.perform(post("/api/portfolios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "baseCurrency": "%s"}
                                """.formatted(name, currency)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    protected void recordPrice(String symbol, String price, String priceDate) throws Exception {
        mvc.perform(post("/api/prices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"symbol": "%s", "price": %s, "priceDate": "%s"}
                                """.formatted(symbol, price, priceDate)))
                .andExpect(status().isCreated());
    }

    protected static String randomSymbol() {
        return "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase(Locale.ROOT);
    }

    protected org.springframework.test.web.servlet.ResultActions recordTrade(String portfolioId, String json)
            throws Exception {
        return mvc.perform(post("/api/portfolios/{id}/transactions", portfolioId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
