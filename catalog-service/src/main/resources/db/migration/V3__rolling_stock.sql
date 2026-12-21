CREATE TABLE carriage_type (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(20) NOT NULL UNIQUE,
    name        VARCHAR(50) NOT NULL,
    seats_count INTEGER     NOT NULL CHECK (seats_count > 0)
);

CREATE TABLE passenger_category (
    code        VARCHAR(20)  PRIMARY KEY,
    name        VARCHAR(50)  NOT NULL,
    coefficient NUMERIC(4,2) NOT NULL CHECK (coefficient >= 0 AND coefficient <= 1),
    max_age     INTEGER
);

CREATE TABLE train (
    id     BIGSERIAL PRIMARY KEY,
    number VARCHAR(10)  NOT NULL UNIQUE,
    name   VARCHAR(100),
    kind   VARCHAR(20)  NOT NULL CHECK (kind IN ('FAST','PASSENGER','HIGH_SPEED')),
    active BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE train_carriage (
    id               BIGSERIAL PRIMARY KEY,
    train_id         BIGINT  NOT NULL REFERENCES train(id) ON DELETE CASCADE,
    carriage_number  INTEGER NOT NULL CHECK (carriage_number > 0),
    carriage_type_id BIGINT  NOT NULL REFERENCES carriage_type(id),
    UNIQUE (train_id, carriage_number)
);
