package com.aysel.paymentservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

// "İşlenmiş olaylar" defterinin bir satırı.
// Her satır: "şu eventId'li olayı şu zamanda işledim".
@Entity
@Table(name = "processed_events")
public class ProcessedEvent {

    // Kimliği biz veriyoruz (olayın eventId'si), otomatik üretmiyoruz.
    // Primary key olduğu için aynı eventId ikinci kez yazılamaz.
    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    // JPA için gerekli boş constructor
    protected ProcessedEvent() {
    }

    public ProcessedEvent(UUID eventId) {
        this.eventId = eventId;
        this.processedAt = Instant.now();
    }

    public UUID getEventId() {
        return eventId;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}