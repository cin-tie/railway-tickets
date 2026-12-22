-- Учётная запись: один человек с логином (или заведённая кассиром без логина)
CREATE TABLE account (
    id          UUID PRIMARY KEY,
    keycloak_id UUID UNIQUE,                 -- NULL: учётка заведена администратором, входа пока нет
    email       VARCHAR(200) NOT NULL,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_account_email ON account (lower(email));

-- Пассажир на учётной записи (и «я», и другие люди)
CREATE TABLE traveler (
    id              UUID PRIMARY KEY,
    account_id      UUID         NOT NULL REFERENCES account(id) ON DELETE CASCADE,
    is_self         BOOLEAN      NOT NULL DEFAULT FALSE,
    last_name       VARCHAR(80)  NOT NULL CHECK (btrim(last_name)   <> ''),
    first_name      VARCHAR(80)  NOT NULL CHECK (btrim(first_name)  <> ''),
    middle_name     VARCHAR(80)  NOT NULL CHECK (btrim(middle_name) <> ''),
    birth_date      DATE         NOT NULL,
    phone           VARCHAR(20)  NOT NULL CHECK (phone ~ '^\+375[0-9]{9}$'),
    document_type   VARCHAR(20)  NOT NULL
                    CHECK (document_type IN ('PASSPORT_RB','ID_CARD_RB','FOREIGN_PASSPORT','BIRTH_CERTIFICATE')),
    document_number VARCHAR(30)  NOT NULL CHECK (btrim(document_number) <> ''),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (account_id, document_number)     -- один человек не добавляется на учётку дважды
);
-- на учётной записи не больше одной записи «Я»
CREATE UNIQUE INDEX uq_traveler_self ON traveler (account_id) WHERE is_self;
CREATE INDEX idx_traveler_account ON traveler (account_id);
CREATE INDEX idx_traveler_name    ON traveler (lower(last_name), lower(first_name));
