package com.aysel.paymentservice.event;

import com.aysel.paymentservice.config.KafkaTopicConfig;
import com.aysel.paymentservice.entity.Payment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class PaymentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventPublisher.class);

    private final KafkaTemplate<String, PaymentCreatedEvent> kafkaTemplate;

    // Spring, KafkaTemplate'i buraya kendisi verir
    public PaymentEventPublisher(KafkaTemplate<String, PaymentCreatedEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    // Ödeme oluşunca "PaymentCreated" olayını Kafka'ya yazar
    public void publishPaymentCreated(Payment payment) {
        PaymentCreatedEvent event = new PaymentCreatedEvent(
                UUID.randomUUID(),          // yeni olay kimliği
                payment.getId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getCreatedAt()
        );

        // send(topic, anahtar, mesaj): gönderme arka planda yapılır, sonucu aşağıda log'a yazarız
        kafkaTemplate.send(KafkaTopicConfig.PAYMENT_CREATED_TOPIC, payment.getId().toString(), event)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("PaymentCreated event could not be sent for payment {}", payment.getId(), error);
                    } else {
                        log.info("PaymentCreated event sent: paymentId={}, partition={}, offset={}",
                                payment.getId(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}