package com.aysel.paymentservice.event;

import com.aysel.paymentservice.config.KafkaTopicConfig;
import com.aysel.paymentservice.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// payment-created kanalını dinler ve ödemeyi "işler".
@Component
public class PaymentEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventConsumer.class);

    private final PaymentService paymentService;

    public PaymentEventConsumer(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @KafkaListener(topics = KafkaTopicConfig.PAYMENT_CREATED_TOPIC)
    public void onPaymentCreated(PaymentCreatedEvent event) {
        log.info("PaymentCreated event received: eventId={}, paymentId={}",
                event.eventId(), event.paymentId());

        // Olay daha önce işlendiyse servis false döner ve hiçbir şey yapmaz.
        boolean processed = paymentService.completePaymentOnce(event.eventId(), event.paymentId());

        if (processed) {
            log.info("Payment completed: paymentId={}", event.paymentId());
        } else {
            log.warn("Duplicate event skipped: eventId={}", event.eventId());
        }
    }
}