// src/main/java/com/aysel/paymentservice/service/PaymentService.java
package com.aysel.paymentservice.service;

import com.aysel.paymentservice.config.KafkaTopicConfig;
import com.aysel.paymentservice.entity.OutboxEvent;
import com.aysel.paymentservice.entity.Payment;
import com.aysel.paymentservice.entity.ProcessedEvent;
import com.aysel.paymentservice.event.PaymentCreatedEvent;
import com.aysel.paymentservice.exception.IdempotencyConflictException;
import com.aysel.paymentservice.repository.OutboxEventRepository;
import com.aysel.paymentservice.repository.PaymentRepository;
import com.aysel.paymentservice.repository.ProcessedEventRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final JsonMapper jsonMapper;                    // Nesneyi JSON yaziya cevirir
    private final TransactionTemplate transactionTemplate;  // Kodla kucuk bir transaction blogu acar

    public PaymentService(PaymentRepository paymentRepository,
                          ProcessedEventRepository processedEventRepository,
                          OutboxEventRepository outboxEventRepository,
                          JsonMapper jsonMapper,
                          TransactionTemplate transactionTemplate) {
        this.paymentRepository = paymentRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.jsonMapper = jsonMapper;
        this.transactionTemplate = transactionTemplate;
    }

    public CreatePaymentResult createPayment(String idempotencyKey, BigDecimal amount, String currency) {

        Optional<Payment> existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return replayOrConflict(existing.get(), idempotencyKey, amount, currency);
        }

        try {
            // Odeme + outbox satiri TEK transaction'da: ya ikisi birden kaydedilir ya hicbiri.
            Payment saved = transactionTemplate.execute(status -> {
                Payment payment = paymentRepository.saveAndFlush(new Payment(idempotencyKey, amount, currency));
                saveOutboxEvent(payment);
                return payment;
            });

            return new CreatePaymentResult(saved, true);
        } catch (DataIntegrityViolationException e) {
            // Ayni anda gelen baska istek kazandi: onun kaydini okuyup ona gore cevap ver
            Payment winner = paymentRepository.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> e);
            return replayOrConflict(winner, idempotencyKey, amount, currency);
        }
    }

    // Olayi olusturur, JSON yazi yapar ve outbox tablosuna yazar.
    // Kafka'ya gondermeyi bu metot YAPMAZ, onu publisher yapacak.
    private void saveOutboxEvent(Payment payment) {
        UUID eventId = UUID.randomUUID();
        PaymentCreatedEvent event = new PaymentCreatedEvent(
                eventId,
                payment.getId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getCreatedAt()
        );

        String payload = jsonMapper.writeValueAsString(event);

        outboxEventRepository.save(new OutboxEvent(
                eventId,
                payment.getId(),
                KafkaTopicConfig.PAYMENT_CREATED_TOPIC,
                payload
        ));
    }

    private CreatePaymentResult replayOrConflict(Payment found, String idempotencyKey,
                                                 BigDecimal amount, String currency) {
        boolean sameRequest = found.getAmount().compareTo(amount) == 0
                && found.getCurrency().equals(currency);

        if (!sameRequest) {
            throw new IdempotencyConflictException(idempotencyKey);
        }
        return new CreatePaymentResult(found, false);
    }

    @Transactional(readOnly = true)
    public Optional<Payment> getPayment(UUID id) {
        return paymentRepository.findById(id);
    }

    // Odemeyi bulur ve COMPLETED yapar.
    // @Transactional: Payment uzerinde yaptigimiz degisiklik metot bitince otomatik
    // veritabanina yazilir (ayrica save cagirmaya gerek yok).
    @Transactional
    public void completePayment(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalStateException("Payment not found: " + paymentId));
        payment.markCompleted();
    }

    // Okuyan taraf (consumer) bunu cagirir: ayni olayi iki kez islemez.
    // Donus: true = olay islendi, false = daha once islenmisti, atlandi.
    // Odemeyi tamamlama ve deftere yazma tek transaction'da: ya ikisi birden olur ya hicbiri.
    @Transactional
    public boolean completePaymentOnce(UUID eventId, UUID paymentId) {
        if (processedEventRepository.existsById(eventId)) {
            return false;
        }
        completePayment(paymentId);
        processedEventRepository.save(new ProcessedEvent(eventId));
        return true;
    }
}