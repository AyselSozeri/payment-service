package com.aysel.paymentservice.exception;

// Aynı Idempotency-Key farklı bir istekle tekrar kullanılırsa fırlatılacak hata
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String idempotencyKey) {
        // super(...): hata mesajını üst sınıfa (RuntimeException) iletir
        super("Idempotency-Key '" + idempotencyKey + "' was already used with a different request");
    }
}