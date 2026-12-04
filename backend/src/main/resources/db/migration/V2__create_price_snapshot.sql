-- Market price of an instrument on a given day. Prices are global (not per portfolio) and
-- expressed in the same currency as the trades on that symbol.
CREATE TABLE price_snapshot (
    id          UUID           PRIMARY KEY,
    symbol      VARCHAR(20)    NOT NULL,
    price_date  DATE           NOT NULL,
    price       NUMERIC(19, 6) NOT NULL CHECK (price > 0),
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL,
    -- One price per symbol and day; the index also serves "latest price per symbol" lookups.
    CONSTRAINT uq_price_snapshot_symbol_date UNIQUE (symbol, price_date)
);
