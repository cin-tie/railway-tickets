CREATE TABLE payment (
    id             UUID PRIMARY KEY,
    order_id       UUID          NOT NULL UNIQUE,        -- один платёж на заказ: идемпотентность
    amount         NUMERIC(12,2) NOT NULL CHECK (amount >= 0),
    currency       VARCHAR(3)    NOT NULL DEFAULT 'BYN',
    status         VARCHAR(20)   NOT NULL CHECK (status IN
                   ('PENDING','COMPLETED','FAILED','REFUNDED','PARTIALLY_REFUNDED')),
    failure_reason VARCHAR(100),
    processed_by   VARCHAR(100),                         -- экземпляр сервиса, обработавший платёж
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_payment_status ON payment (status, created_at);

CREATE TABLE refund (
    id         UUID PRIMARY KEY,
    payment_id UUID          NOT NULL REFERENCES payment(id),
    order_id   UUID          NOT NULL UNIQUE,            -- один возврат на заказ
    amount     NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    currency   VARCHAR(3)    NOT NULL,
    reason     VARCHAR(100),
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_refund_payment ON refund (payment_id);

CREATE TABLE outbox (
    id           UUID PRIMARY KEY,
    routing_key  VARCHAR(100) NOT NULL,
    payload      JSONB        NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ
);
CREATE INDEX idx_outbox_unpublished ON outbox (created_at) WHERE published_at IS NULL;

CREATE TABLE processed_message (
    message_id   UUID        NOT NULL,
    consumer     VARCHAR(50) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (message_id, consumer)
);
