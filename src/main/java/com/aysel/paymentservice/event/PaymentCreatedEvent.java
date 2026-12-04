package com.aysel.paymentservice.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// Kafka'ya yazılacak "ödeme oluşturuldu" olayı
public record PaymentCreatedEvent(
        UUID eventId,        // Bu olayın benzersiz kimliği (tüketici tarafı aynı olayı iki kez işlememek için kullanacak)
        UUID paymentId,      // Hangi ödeme
        BigDecimal amount,
        String currency,
        Instant createdAt
) {
}