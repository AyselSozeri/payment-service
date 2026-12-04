-- src/main/resources/db/migration/V2__create_outbox.sql
-- Outbox tablosu: Kafka'ya gonderilecek olaylarin bekleme kutusu.
-- Odeme kaydedilirken olay da bu tabloya AYNI transaction icinde yazilir.

CREATE TABLE outbox_events (
    id            UUID                     NOT NULL PRIMARY KEY,  -- olayin benzersiz kimligi
    aggregate_id  UUID                     NOT NULL,              -- olay hangi odemeyle ilgili (payment id)
    topic         VARCHAR(255)             NOT NULL,              -- hangi Kafka topic'ine gidecek
    payload       TEXT                     NOT NULL,              -- olayin kendisi, JSON yazi olarak
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,              -- tabloya yazildigi an
    published_at  TIMESTAMP WITH TIME ZONE                        -- Kafka'ya gonderildigi an; bos (NULL) = henuz gonderilmedi
);

-- Publisher sadece "henuz gonderilmemis" satirlari arayacak.
-- Bu indeks, o aramayi hizli yapar (sadece published_at bos olan satirlari kapsar).
CREATE INDEX idx_outbox_unpublished ON outbox_events (created_at) WHERE published_at IS NULL;