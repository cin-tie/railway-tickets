CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE trip (
    id           BIGSERIAL PRIMARY KEY,
    route_id     BIGINT      NOT NULL REFERENCES route(id),
    departure_at TIMESTAMPTZ NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED'
                 CHECK (status IN ('SCHEDULED','CANCELLED','DEPARTED','COMPLETED')),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (route_id, departure_at)
);
CREATE INDEX idx_trip_departure ON trip (departure_at);

CREATE TABLE trip_carriage (
    trip_id          BIGINT  NOT NULL REFERENCES trip(id) ON DELETE CASCADE,
    carriage_number  INTEGER NOT NULL,
    carriage_type_id BIGINT  NOT NULL REFERENCES carriage_type(id),
    PRIMARY KEY (trip_id, carriage_number)
);

CREATE TABLE fare (
    id               BIGSERIAL PRIMARY KEY,
    route_id         BIGINT        NOT NULL REFERENCES route(id),
    carriage_type_id BIGINT        NOT NULL REFERENCES carriage_type(id),
    price_per_km     NUMERIC(8,4)  NOT NULL CHECK (price_per_km > 0),
    valid_from       DATE          NOT NULL,
    valid_to         DATE,
    CHECK (valid_to IS NULL OR valid_to >= valid_from),
    EXCLUDE USING gist (
        route_id WITH =, carriage_type_id WITH =,
        daterange(valid_from, valid_to, '[]') WITH &&
    )
);
