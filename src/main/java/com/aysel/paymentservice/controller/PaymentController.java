package com.aysel.paymentservice.controller;

import com.aysel.paymentservice.dto.PaymentRequest;
import com.aysel.paymentservice.dto.PaymentResponse;
import com.aysel.paymentservice.entity.Payment;
import com.aysel.paymentservice.exception.PaymentNotFoundException;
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

import java.util.UUID;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PaymentRequest request) {

        CreatePaymentResult result =
                paymentService.createPayment(idempotencyKey, request.amount(), request.currency());

        // Yeni ödeme: 201 Created, daha önce oluşmuş ödeme (tekrar istek): 200 OK
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(PaymentResponse.from(result.payment()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPayment(@PathVariable UUID id) {
        // Ödeme yoksa PaymentNotFoundException fırlatılır, GlobalExceptionHandler 404 JSON'a çevirir
        Payment payment = paymentService.getPayment(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));

        return ResponseEntity.ok(PaymentResponse.from(payment));
    }
}