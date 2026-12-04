-- src/main/resources/db/migration/V1__create_tables.sql
-- Ilk surum: uygulamanin ihtiyac duydugu iki tabloyu olusturur.

-- Odemeler tablosu (Payment entity'sine karsilik gelir)
CREATE TABLE payments (
    id               UUID                     NOT NULL PRIMARY KEY,
    idempotency_key  VARCHAR(255)             NOT NULL,
    amount           NUMERIC(19, 2)           NOT NULL,
    currency         VARCHAR(3)               NOT NULL,
    status           VARCHAR(255)             NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    -- Ayni idempotency key ile iki odeme olmasini veritabani seviyesinde engeller
    CONSTRAINT uk_payments_idempotency_key UNIQUE (idempotency_key)
);

-- Islenmis event'lerin kaydi (idempotent consumer icin)
CREATE TABLE processed_events (
    event_id      UUID                     NOT NULL PRIMARY KEY,
    processed_at  TIMESTAMP WITH TIME ZONE NOT NULL
);