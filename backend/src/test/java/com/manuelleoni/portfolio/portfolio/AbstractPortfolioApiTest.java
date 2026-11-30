package com.manuelleoni.portfolio.portfolio;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

    protected org.springframework.test.web.servlet.ResultActions recordTrade(String portfolioId, String json)
            throws Exception {
        return mvc.perform(post("/api/portfolios/{id}/transactions", portfolioId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
