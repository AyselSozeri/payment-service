package com.aysel.paymentservice.controller;

import com.aysel.paymentservice.entity.Payment;
import com.aysel.paymentservice.exception.IdempotencyConflictException;
import com.aysel.paymentservice.service.CreatePaymentResult;
import com.aysel.paymentservice.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sadece web katmanını (PaymentController + GlobalExceptionHandler + validation) ayağa kaldırır.
@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    // Sahte tarayıcı: gerçek sunucu açmadan HTTP isteği gönderir.
    @Autowired
    private MockMvc mockMvc;

    // Gerçek servis yerine sahtesi: veritabanına ve Kafka'ya gitmez.
    @MockitoBean
    private PaymentService paymentService;

    private static final String VALID_BODY = "{\"amount\": 100.00, \"currency\": \"TRY\"}";

    @Test
    void createPayment_newPayment_returns201() throws Exception {
        Payment payment = new Payment("key-1", new BigDecimal("100.00"), "TRY");
        when(paymentService.createPayment(eq("key-1"), any(BigDecimal.class), eq("TRY")))
                .thenReturn(new CreatePaymentResult(payment, true));

        mockMvc.perform(post("/payments")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.currency").value("TRY"));
    }

    @Test
    void createPayment_replayedRequest_returns200() throws Exception {
        Payment payment = new Payment("key-1", new BigDecimal("100.00"), "TRY");
        // created = false: bu anahtarla ödeme zaten vardı
        when(paymentService.createPayment(eq("key-1"), any(BigDecimal.class), eq("TRY")))
                .thenReturn(new CreatePaymentResult(payment, false));

        mockMvc.perform(post("/payments")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk());
    }

    @Test
    void createPayment_negativeAmount_returns400() throws Exception {
        mockMvc.perform(post("/payments")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": -5, \"currency\": \"TRY\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void createPayment_missingIdempotencyKey_returns400() throws Exception {
        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createPayment_keyReusedWithDifferentPayload_returns409() throws Exception {
        when(paymentService.createPayment(eq("key-1"), any(BigDecimal.class), eq("TRY")))
                .thenThrow(new IdempotencyConflictException("key-1"));

        mockMvc.perform(post("/payments")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Idempotency conflict"));
    }

    @Test
    void getPayment_unknownId_returns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(paymentService.getPayment(id)).thenReturn(Optional.empty());

        mockMvc.perform(get("/payments/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Payment not found"));
    }
}