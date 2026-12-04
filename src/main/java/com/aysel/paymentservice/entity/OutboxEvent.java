// src/main/java/com/aysel/paymentservice/entity/OutboxEvent.java
package com.aysel.paymentservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

// Outbox: Kafka'ya gonderilecek olaylarin veritabaninda bekledigi kutu.
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    // Id'yi biz veriyoruz (Hibernate uretmiyor), bu yuzden @GeneratedValue yok
    @Id
    private UUID id;

    // Bu olay hangi odemeyle ilgili
    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    // Olay hangi Kafka topic'ine gidecek
    @Column(nullable = false)
    private String topic;

    // Olayin kendisi, JSON yazi olarak. Veritabaninda TEXT tipinde (uzun yazi)
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Kafka'ya gonderildigi an. null ise henuz gonderilmemis demek
    @Column(name = "published_at")
    private Instant publishedAt;

    // JPA'nin kullandigi bos constructor
    protected OutboxEvent() {
    }

    // Yeni outbox satiri olustururken kullanacagimiz constructor
    public OutboxEvent(UUID id, UUID aggregateId, String topic, String payload) {
        this.id = id;
        this.aggregateId = aggregateId;
        this.topic = topic;
        this.payload = payload;
        this.createdAt = Instant.now();  // Henuz gonderilmedi: publishedAt null kalir
    }

    // Publisher, olayi Kafka'ya basariyla yollayinca bunu cagiracak
    public void markPublished() {
        this.publishedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public String getTopic() {
        return topic;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}