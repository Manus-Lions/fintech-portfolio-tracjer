package com.manuelleoni.portfolio.price;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;

/** Runs the price API scenarios against the in-memory H2 database (no Docker needed). */
@SpringBootTest
@AutoConfigureMockMvc
class PriceApiIntegrationTest extends AbstractPriceApiTest {
}
