package com.manuelleoni.portfolio.price;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * REST scenarios of the price endpoints, run on H2 ({@link PriceApiIntegrationTest}) and on
 * PostgreSQL ({@link PriceApiPostgresIT}).
 *
 * <p>Prices are global, not scoped to a portfolio, so every test works on its own random symbol
 * to stay independent of the others sharing the database.
 */
abstract class AbstractPriceApiTest {

    @Autowired
    protected MockMvc mvc;

    @Test
    void recordsAPriceAndNormalisesTheSymbol() throws Exception {
        String symbol = randomSymbol();

        recordPrice(symbol.toLowerCase(), "123.45", "2026-03-02")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/prices/" + symbol))
                .andExpect(jsonPath("$.symbol").value(symbol))
                .andExpect(jsonPath("$.priceDate").value("2026-03-02"))
                .andExpect(jsonPath("$.price").value(123.45));
    }

    @Test
    void replacesThePriceOfTheSameDayInsteadOfDuplicatingIt() throws Exception {
        String symbol = randomSymbol();
        recordPrice(symbol, "10", "2026-03-02").andExpect(status().isCreated());

        recordPrice(symbol, "11.5", "2026-03-02")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(11.5));

        mvc.perform(get("/api/prices/{symbol}", symbol))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].price").value(11.5));
    }

    @Test
    void listsThePriceHistoryMostRecentFirst() throws Exception {
        String symbol = randomSymbol();
        recordPrice(symbol, "10", "2026-03-02");
        recordPrice(symbol, "12", "2026-03-04");
        recordPrice(symbol, "11", "2026-03-03");

        mvc.perform(get("/api/prices/{symbol}", symbol.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].priceDate").value("2026-03-04"))
                .andExpect(jsonPath("$[1].priceDate").value("2026-03-03"))
                .andExpect(jsonPath("$[2].priceDate").value("2026-03-02"));
    }

    @Test
    void returnsAnEmptyHistoryForASymbolNeverPriced() throws Exception {
        mvc.perform(get("/api/prices/{symbol}", randomSymbol()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rejectsInvalidPricesWithFieldErrors() throws Exception {
        String tomorrow = LocalDate.now().plusDays(1).toString();

        recordPrice(randomSymbol(), "0", tomorrow)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.priceDate").exists());
    }

    private ResultActions recordPrice(String symbol, String price, String priceDate) throws Exception {
        return mvc.perform(post("/api/prices")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"symbol": "%s", "price": %s, "priceDate": "%s"}
                        """.formatted(symbol, price, priceDate)));
    }

    private static String randomSymbol() {
        return "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase(Locale.ROOT);
    }
}
