package com.aysel.paymentservice.service;

import com.aysel.paymentservice.entity.Payment;
import com.aysel.paymentservice.entity.ProcessedEvent;
import com.aysel.paymentservice.event.PaymentEventPublisher;
import com.aysel.paymentservice.exception.IdempotencyConflictException;
import com.aysel.paymentservice.repository.PaymentRepository;
import com.aysel.paymentservice.repository.ProcessedEventRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final PaymentEventPublisher eventPublisher;

    public PaymentService(PaymentRepository paymentRepository,
                          ProcessedEventRepository processedEventRepository,
                          PaymentEventPublisher eventPublisher) {
        this.paymentRepository = paymentRepository;
        this.processedEventRepository = processedEventRepository;
        this.eventPublisher = eventPublisher;
    }

    public CreatePaymentResult createPayment(String idempotencyKey, BigDecimal amount, String currency) {

        Optional<Payment> existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return replayOrConflict(existing.get(), idempotencyKey, amount, currency);
        }

        try {
            Payment saved = paymentRepository.save(new Payment(idempotencyKey, amount, currency));

            // Ödeme veritabanına kaydedildi, şimdi olayı yayınla.
            // Sadece YENİ ödemede yayınlıyoruz, tekrar gelen istekte yayınlamıyoruz.
            eventPublisher.publishPaymentCreated(saved);

            return new CreatePaymentResult(saved, true);
        } catch (DataIntegrityViolationException e) {
            Payment winner = paymentRepository.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> e);
            return replayOrConflict(winner, idempotencyKey, amount, currency);
        }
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

    // Ödemeyi bulur ve COMPLETED yapar.
    // @Transactional: Payment üzerinde yaptığımız değişiklik metot bitince otomatik
    // veritabanına yazılır (ayrıca save çağırmaya gerek yok).
    @Transactional
    public void completePayment(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalStateException("Payment not found: " + paymentId));
        payment.markCompleted();
    }

    // Okuyan taraf (consumer) bunu çağırır: aynı olayı iki kez işlemez.
    // Dönüş: true = olay işlendi, false = daha önce işlenmişti, atlandı.
    // Ödemeyi tamamlama ve deftere yazma tek transaction'da: ya ikisi birden olur ya hiçbiri.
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