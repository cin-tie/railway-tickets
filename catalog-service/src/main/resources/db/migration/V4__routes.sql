CREATE TABLE route (
    id       BIGSERIAL PRIMARY KEY,
    code     VARCHAR(20)  NOT NULL UNIQUE,
    name     VARCHAR(150) NOT NULL,
    train_id BIGINT       NOT NULL REFERENCES train(id),
    active   BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE route_stop (
    id                   BIGSERIAL PRIMARY KEY,
    route_id             BIGINT  NOT NULL REFERENCES route(id) ON DELETE CASCADE,
    stop_order           INTEGER NOT NULL CHECK (stop_order >= 1),
    station_id           BIGINT  NOT NULL REFERENCES station(id),
    arrival_offset_min   INTEGER CHECK (arrival_offset_min >= 0),
    departure_offset_min INTEGER CHECK (departure_offset_min >= 0),
    distance_km          INTEGER NOT NULL CHECK (distance_km >= 0),
    CHECK (arrival_offset_min IS NULL OR departure_offset_min IS NULL
           OR departure_offset_min >= arrival_offset_min),
    UNIQUE (route_id, stop_order),
    UNIQUE (route_id, station_id)
);
