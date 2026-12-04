// src/test/java/com/aysel/paymentservice/service/PaymentServiceTest.java
package com.aysel.paymentservice.service;

import com.aysel.paymentservice.config.KafkaTopicConfig;
import com.aysel.paymentservice.entity.OutboxEvent;
import com.aysel.paymentservice.entity.Payment;
import com.aysel.paymentservice.entity.PaymentStatus;
import com.aysel.paymentservice.entity.ProcessedEvent;
import com.aysel.paymentservice.exception.IdempotencyConflictException;
import com.aysel.paymentservice.repository.OutboxEventRepository;
import com.aysel.paymentservice.repository.PaymentRepository;
import com.aysel.paymentservice.repository.ProcessedEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Mockito'yu JUnit'e baglar: @Mock alanlari otomatik sahte nesneye cevrilir.
@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    // Sahte nesneler: gercek veritabanina / Kafka'ya gitmezler.
    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private PlatformTransactionManager transactionManager;

    // Test edilen gercek sinif. @BeforeEach icinde kendimiz olusturuyoruz.
    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        // Gercek JsonMapper: outbox'a yazilan JSON'u gercekten uretir.
        // TransactionTemplate: sahte transaction manager ile calisir, blogun icindeki kodu aynen calistirir.
        paymentService = new PaymentService(
                paymentRepository,
                processedEventRepository,
                outboxEventRepository,
                JsonMapper.builder().build(),
                new TransactionTemplate(transactionManager)
        );
    }

    @Test
    void createPayment_newKey_savesPaymentAndWritesOutboxEvent() {
        // Arrange (hazirlik): bu anahtarla kayit yok; saveAndFlush cagrilinca aldigi nesneyi geri dondur
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act (calistir)
        CreatePaymentResult result = paymentService.createPayment("key-1", new BigDecimal("100.00"), "TRY");

        // Assert (dogrula)
        assertThat(result.created()).isTrue();
        assertThat(result.payment().getStatus()).isEqualTo(PaymentStatus.CREATED);

        // Outbox'a dogru topic ile, icinde JSON olan bir satir yazilmis olmali
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());
        OutboxEvent outboxEvent = captor.getValue();
        assertThat(outboxEvent.getTopic()).isEqualTo(KafkaTopicConfig.PAYMENT_CREATED_TOPIC);
        assertThat(outboxEvent.getPayload()).contains("TRY");
        assertThat(outboxEvent.getPublishedAt()).isNull();  // Henuz Kafka'ya gonderilmedi
    }

    @Test
    void createPayment_sameKeySamePayload_returnsExistingWithoutNewEvent() {
        Payment existing = new Payment("key-1", new BigDecimal("100.00"), "TRY");
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        // 100.0 ile 100.00 ayni sayi: compareTo ile esit sayilmali
        CreatePaymentResult result = paymentService.createPayment("key-1", new BigDecimal("100.0"), "TRY");

        assertThat(result.created()).isFalse();
        assertThat(result.payment()).isSameAs(existing);
        verify(paymentRepository, never()).saveAndFlush(any());
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void createPayment_sameKeyDifferentPayload_throwsConflict() {
        Payment existing = new Payment("key-1", new BigDecimal("100.00"), "TRY");
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> paymentService.createPayment("key-1", new BigDecimal("999.00"), "TRY"))
                .isInstanceOf(IdempotencyConflictException.class);

        verify(paymentRepository, never()).saveAndFlush(any());
        verify(outboxEventRepository, never()).save(any());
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
        // Olay "islendi" diye deftere yazilmali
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
        // Odemeye bakilmamali, deftere de yeniden yazilmamali
        verify(paymentRepository, never()).findById(any());
        verify(processedEventRepository, never()).save(any());
    }
}