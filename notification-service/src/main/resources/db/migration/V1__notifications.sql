CREATE TABLE notification (
    id              UUID PRIMARY KEY,
    order_id        UUID         NOT NULL,
    kind            VARCHAR(20)  NOT NULL CHECK (kind IN ('ORDER_CONFIRMED','ORDER_CANCELLED','ORDER_REFUNDED')),
    recipient       VARCHAR(200) NOT NULL,
    subject         VARCHAR(300) NOT NULL,
    body            TEXT         NOT NULL,
    status          VARCHAR(10)  NOT NULL CHECK (status IN ('PENDING','SENT','FAILED')),
    attempts        INTEGER      NOT NULL DEFAULT 0,
    error           VARCHAR(500),
    next_attempt_at TIMESTAMPTZ  NOT NULL DEFAULT now(),   -- когда письмо можно (снова) брать в работу
    sent_by         VARCHAR(100),                          -- экземпляр сервиса, отправивший письмо
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    sent_at         TIMESTAMPTZ,
    UNIQUE (order_id, kind)                                -- одно письмо каждого вида на заказ
);
CREATE INDEX idx_notification_due ON notification (next_attempt_at) WHERE status = 'PENDING';
CREATE INDEX idx_notification_status ON notification (status, created_at);

CREATE TABLE processed_message (
    message_id   UUID        NOT NULL,
    consumer     VARCHAR(50) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (message_id, consumer)
);
