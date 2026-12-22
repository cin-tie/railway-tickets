CREATE TABLE orders (
    id                 UUID PRIMARY KEY,
    account_id         UUID         NOT NULL,        -- учётная запись (passenger-service)
    created_by         VARCHAR(100) NOT NULL,        -- кто оформил: логин администратора
    trip_id            BIGINT       NOT NULL,
    from_order         INTEGER      NOT NULL,
    to_order           INTEGER      NOT NULL,
    from_station_code  VARCHAR(10)  NOT NULL,
    from_station_name  VARCHAR(100) NOT NULL,
    to_station_code    VARCHAR(10)  NOT NULL,
    to_station_name    VARCHAR(100) NOT NULL,
    train_number       VARCHAR(10)  NOT NULL,
    departure_at       TIMESTAMPTZ  NOT NULL,        -- со станции посадки
    arrival_at         TIMESTAMPTZ  NOT NULL,
    contact_email      VARCHAR(200) NOT NULL,
    status             VARCHAR(20)  NOT NULL CHECK (status IN
        ('PENDING','RESERVED','CONFIRMED','CANCELLED','REJECTED','REFUND_PENDING','REFUNDED')),
    cancel_reason      VARCHAR(30),                  -- PAYMENT_FAILED, EXPIRED, BY_ADMIN, TIMEOUT, SEATS_TAKEN ...
    total_amount       NUMERIC(12,2) NOT NULL CHECK (total_amount >= 0),
    refund_amount      NUMERIC(12,2),
    currency           VARCHAR(3)   NOT NULL DEFAULT 'BYN',
    expires_at         TIMESTAMPTZ,                  -- PENDING: ждём inventory; RESERVED: дедлайн оплаты
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version            BIGINT       NOT NULL DEFAULT 0,
    CHECK (to_order > from_order)
);
CREATE INDEX idx_orders_account ON orders (account_id);
CREATE INDEX idx_orders_trip    ON orders (trip_id);
CREATE INDEX idx_orders_status  ON orders (status, created_at);
CREATE INDEX idx_orders_pending ON orders (expires_at) WHERE status = 'PENDING';

CREATE SEQUENCE ticket_number_seq START 1;

CREATE TABLE ticket (
    id               UUID PRIMARY KEY,
    order_id         UUID          NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    ticket_number    VARCHAR(20)   UNIQUE,            -- NULL до выпуска
    barcode_token    VARCHAR(64)   UNIQUE,
    carriage_number  INTEGER       NOT NULL,
    seat_number      INTEGER       NOT NULL,
    carriage_type    VARCHAR(20)   NOT NULL,
    category         VARCHAR(20)   NOT NULL,
    price            NUMERIC(12,2) NOT NULL,
    -- снимок пассажира на момент покупки
    traveler_id      UUID          NOT NULL,          -- справка; внешнего ключа нет (чужая БД)
    last_name        VARCHAR(80)   NOT NULL,
    first_name       VARCHAR(80)   NOT NULL,
    middle_name      VARCHAR(80)   NOT NULL,
    birth_date       DATE          NOT NULL,
    phone            VARCHAR(20)   NOT NULL,
    document_type    VARCHAR(20)   NOT NULL
                     CHECK (document_type IN ('PASSPORT_RB','ID_CARD_RB','FOREIGN_PASSPORT','BIRTH_CERTIFICATE')),
    document_number  VARCHAR(30)   NOT NULL,
    status           VARCHAR(10)   NOT NULL CHECK (status IN ('RESERVED','ISSUED','REFUNDED','CANCELLED')),
    issued_at        TIMESTAMPTZ,
    UNIQUE (order_id, carriage_number, seat_number)
);
CREATE INDEX idx_ticket_document ON ticket (document_number);

CREATE TABLE order_status_history (
    id          BIGSERIAL PRIMARY KEY,
    order_id    UUID         NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    from_status VARCHAR(20),
    to_status   VARCHAR(20)  NOT NULL,
    reason      VARCHAR(200),
    actor       VARCHAR(100) NOT NULL,      -- логин администратора или имя сервиса
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_history_order ON order_status_history (order_id);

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
