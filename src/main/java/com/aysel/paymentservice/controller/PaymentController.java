package com.aysel.paymentservice.controller;

import com.aysel.paymentservice.dto.PaymentRequest;
import com.aysel.paymentservice.dto.PaymentResponse;
import com.aysel.paymentservice.entity.Payment;
import com.aysel.paymentservice.service.CreatePaymentResult;
import com.aysel.paymentservice.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/payments")  // Bu sınıftaki tüm adresler /payments ile başlar
public class PaymentController {

    private final PaymentService paymentService;

    // Spring, PaymentService'i buraya kendisi verir (dependency injection)
    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // POST /payments -> yeni ödeme oluşturur (aynı anahtar gelirse eskisini döndürür)
    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestHeader("Idempotency-Key") String idempotencyKey,  // header'dan okunur
            @Valid @RequestBody PaymentRequest request) {             // @Valid: PaymentRequest'teki kuralları kontrol et

        CreatePaymentResult result = paymentService.createPayment(idempotencyKey, request.amount(), request.currency());

        // Yeni oluştuysa 201 Created, daha önce varsa 200 OK
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;

        return ResponseEntity.status(status).body(PaymentResponse.from(result.payment()));
    }

    // GET /payments/{id} -> id ile ödeme getirir
    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPayment(@PathVariable UUID id) {  // adresteki {id} buraya gelir
        Optional<Payment> payment = paymentService.getPayment(id);

        if (payment.isPresent()) {
            return ResponseEntity.ok(PaymentResponse.from(payment.get()));  // 200 OK
        }
        return ResponseEntity.notFound().build();  // 404 Not Found
    }
}