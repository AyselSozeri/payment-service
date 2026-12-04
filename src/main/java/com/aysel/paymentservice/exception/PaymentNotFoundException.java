package com.aysel.paymentservice.exception;

import java.util.UUID;

// Verilen id ile ödeme bulunamadığında fırlatılır.
// GlobalExceptionHandler bunu yakalayıp 404 JSON cevabına çevirecek.
public class PaymentNotFoundException extends RuntimeException {

    public PaymentNotFoundException(UUID id) {
        super("Payment not found: " + id);
    }
}