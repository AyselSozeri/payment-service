package com.aysel.paymentservice.service;

import com.aysel.paymentservice.entity.Payment;
import com.aysel.paymentservice.entity.PaymentStatus;
import com.aysel.paymentservice.entity.ProcessedEvent;
import com.aysel.paymentservice.event.PaymentEventPublisher;
import com.aysel.paymentservice.exception.IdempotencyConflictException;
import com.aysel.paymentservice.repository.PaymentRepository;
import com.aysel.paymentservice.repository.ProcessedEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Mockito'yu JUnit'e bağlar: @Mock alanları otomatik sahte nesneye çevrilir.
@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    // Sahte nesneler: gerçek veritabanına / Kafka'ya gitmezler.
    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    @Mock
    private PaymentEventPublisher eventPublisher;

    // Test edilen gerçek sınıf; yukarıdaki sahteler constructor'ına verilir.
    @InjectMocks
    private PaymentService paymentService;

    @Test
    void createPayment_newKey_savesPaymentAndPublishesEvent() {
        // Arrange (hazırlık): bu anahtarla kayıt yok; save çağrılınca aldığı nesneyi geri döndür
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act (çalıştır)
        CreatePaymentResult result = paymentService.createPayment("key-1", new BigDecimal("100.00"), "TRY");

        // Assert (doğrula)
        assertThat(result.created()).isTrue();
        assertThat(result.payment().getStatus()).isEqualTo(PaymentStatus.CREATED);
        verify(eventPublisher).publishPaymentCreated(any(Payment.class));
    }

    @Test
    void createPayment_sameKeySamePayload_returnsExistingWithoutNewEvent() {
        Payment existing = new Payment("key-1", new BigDecimal("100.00"), "TRY");
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        // 100.0 ile 100.00 aynı sayı: compareTo ile eşit sayılmalı
        CreatePaymentResult result = paymentService.createPayment("key-1", new BigDecimal("100.0"), "TRY");

        assertThat(result.created()).isFalse();
        assertThat(result.payment()).isSameAs(existing);
        verify(paymentRepository, never()).save(any());
        verify(eventPublisher, never()).publishPaymentCreated(any());
    }

    @Test
    void createPayment_sameKeyDifferentPayload_throwsConflict() {
        Payment existing = new Payment("key-1", new BigDecimal("100.00"), "TRY");
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> paymentService.createPayment("key-1", new BigDecimal("999.00"), "TRY"))
                .isInstanceOf(IdempotencyConflictException.class);

        verify(paymentRepository, never()).save(any());
        verify(eventPublisher, never()).publishPaymentCreated(any());
    }

    @Test
    void completePaymentOnce_newEvent_completesPaymentAndRecordsEvent() {
        UUID eventId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        Payment payment = new Payment("key-1", new BigDecimal("100.00"), "TRY");
        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(payment));

        boolean processed = paymentService.completePaymentOnce(eventId, paymentId);

        assertThat(processed).isTrue();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        // Olay "işlendi" diye deftere yazılmalı
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void completePaymentOnce_duplicateEvent_doesNothing() {
        UUID eventId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        // Defterde bu olay zaten var
        when(processedEventRepository.existsById(eventId)).thenReturn(true);

        boolean processed = paymentService.completePaymentOnce(eventId, paymentId);

        assertThat(processed).isFalse();
        // Ödemeye bakılmamalı, deftere de yeniden yazılmamalı
        verify(paymentRepository, never()).findById(any());
        verify(processedEventRepository, never()).save(any());
    }
}