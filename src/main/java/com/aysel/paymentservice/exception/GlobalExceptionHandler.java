package com.aysel.paymentservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice  // Tüm controller'lardan fırlatılan hataları burada yakalarız
public class GlobalExceptionHandler {

    // @Valid kuralları ihlal edilince Spring bu hatayı fırlatır
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();

        return buildResponse(HttpStatus.BAD_REQUEST, "Validation failed", details);
    }

    // Idempotency-Key header'ı hiç gönderilmezse bu hata fırlatılır
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingHeader(MissingRequestHeaderException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, "Missing required header",
                List.of(ex.getHeaderName() + " header is required"));
    }

    // Aynı Idempotency-Key farklı bir istekle kullanılınca 409 Conflict dön
    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<ErrorResponse> handleIdempotencyConflict(IdempotencyConflictException ex) {
        return buildResponse(HttpStatus.CONFLICT, "Idempotency conflict", List.of(ex.getMessage()));
    }

    // Olmayan bir ödeme sorulunca 404 Not Found dön (diğer hatalarla aynı JSON biçiminde)
    @ExceptionHandler(PaymentNotFoundException.class)
    public ResponseEntity<ErrorResponse> handlePaymentNotFound(PaymentNotFoundException ex) {
        return buildResponse(HttpStatus.NOT_FOUND, "Payment not found", List.of(ex.getMessage()));
    }

    // Standart cevabı oluşturan yardımcı metot
    private ResponseEntity<ErrorResponse> buildResponse(HttpStatus status, String message, List<String> details) {
        ErrorResponse body = new ErrorResponse(Instant.now(), status.value(), message, details);
        return ResponseEntity.status(status).body(body);
    }
}