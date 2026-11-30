package com.manuelleoni.portfolio.portfolio;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;

/** Runs the API scenarios against the in-memory H2 database (no Docker needed). */
@SpringBootTest
@AutoConfigureMockMvc
class PortfolioApiIntegrationTest extends AbstractPortfolioApiTest {
}
