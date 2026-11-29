CREATE TABLE portfolio (
    id            UUID          PRIMARY KEY,
    name          VARCHAR(100)  NOT NULL,
    base_currency VARCHAR(3)    NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE portfolio_transaction (
    id           UUID           PRIMARY KEY,
    portfolio_id UUID           NOT NULL REFERENCES portfolio (id),
    symbol       VARCHAR(20)    NOT NULL,
    type         VARCHAR(4)     NOT NULL CHECK (type IN ('BUY', 'SELL')),
    quantity     NUMERIC(19, 6) NOT NULL CHECK (quantity > 0),
    price        NUMERIC(19, 6) NOT NULL CHECK (price > 0),
    fee          NUMERIC(19, 6) NOT NULL DEFAULT 0 CHECK (fee >= 0),
    trade_date   DATE           NOT NULL,
    recorded_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_transaction_portfolio_date
    ON portfolio_transaction (portfolio_id, trade_date, recorded_at);
