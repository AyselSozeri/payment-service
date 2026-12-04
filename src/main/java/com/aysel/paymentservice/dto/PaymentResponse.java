package com.aysel.paymentservice.dto;

import com.aysel.paymentservice.entity.Payment;
import com.aysel.paymentservice.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// İstemciye cevap olarak döneceğimiz veri
public record PaymentResponse(
        UUID id,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        Instant createdAt
) {

    // Payment entity'sini PaymentResponse'a çeviren yardımcı metot
    // static: nesne oluşturmadan PaymentResponse.from(payment) şeklinde çağrılır
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getCreatedAt()
        );
    }
}