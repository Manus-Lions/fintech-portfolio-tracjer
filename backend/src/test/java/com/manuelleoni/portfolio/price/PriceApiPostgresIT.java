package com.manuelleoni.portfolio.price;

import com.manuelleoni.portfolio.support.PostgresIntegrationTest;

/** Runs the price API scenarios against a real PostgreSQL started by Testcontainers. */
@PostgresIntegrationTest
class PriceApiPostgresIT extends AbstractPriceApiTest {
}
