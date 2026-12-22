CREATE EXTENSION IF NOT EXISTS btree_gist;

-- Копия рейса: сервис получает её из события trip.scheduled
CREATE TABLE trip_inventory (
    trip_id      BIGINT PRIMARY KEY,
    stops_count  INTEGER     NOT NULL CHECK (stops_count >= 2),
    departure_at TIMESTAMPTZ NOT NULL,
    status       VARCHAR(10) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','CLOSED'))
);

-- Снимок состава рейса
CREATE TABLE trip_carriage (
    trip_id         BIGINT      NOT NULL REFERENCES trip_inventory(trip_id) ON DELETE CASCADE,
    carriage_number INTEGER     NOT NULL,
    carriage_type   VARCHAR(20) NOT NULL,
    seats_count     INTEGER     NOT NULL CHECK (seats_count > 0),
    PRIMARY KEY (trip_id, carriage_number)
);

-- Если отмена рейса пришла раньше его создания, помним об этом
CREATE TABLE closed_trip (
    trip_id   BIGINT PRIMARY KEY,
    closed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Занятые участки мест
CREATE TABLE seat_reservation (
    id              UUID PRIMARY KEY,
    order_id        UUID        NOT NULL,
    trip_id         BIGINT      NOT NULL,
    carriage_number INTEGER     NOT NULL,
    seat_number     INTEGER     NOT NULL CHECK (seat_number > 0),
    from_order      INTEGER     NOT NULL,
    to_order        INTEGER     NOT NULL,
    status          VARCHAR(10) NOT NULL CHECK (status IN ('HELD','CONFIRMED','RELEASED')),
    release_reason  VARCHAR(20) CHECK (release_reason IN ('CANCELLED','EXPIRED','REFUNDED')),
    expires_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (to_order > from_order),
    FOREIGN KEY (trip_id, carriage_number) REFERENCES trip_carriage (trip_id, carriage_number),
    EXCLUDE USING gist (
        trip_id WITH =, carriage_number WITH =, seat_number WITH =,
        int4range(from_order, to_order) WITH &&
    ) WHERE (status IN ('HELD','CONFIRMED'))
);
CREATE INDEX idx_res_order  ON seat_reservation (order_id);
CREATE INDEX idx_res_expiry ON seat_reservation (expires_at) WHERE status = 'HELD';
CREATE INDEX idx_res_trip   ON seat_reservation (trip_id) WHERE status IN ('HELD','CONFIRMED');

-- Идемпотентность потребителей
CREATE TABLE processed_message (
    message_id   UUID        NOT NULL,
    consumer     VARCHAR(50) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (message_id, consumer)
);

-- Transactional Outbox (публикатор добавим вместе с заказами)
CREATE TABLE outbox (
    id           UUID PRIMARY KEY,
    routing_key  VARCHAR(100) NOT NULL,
    payload      JSONB        NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ
);
CREATE INDEX idx_outbox_unpublished ON outbox (created_at) WHERE published_at IS NULL;
