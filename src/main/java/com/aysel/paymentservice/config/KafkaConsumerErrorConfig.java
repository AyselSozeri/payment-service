package com.aysel.paymentservice.config;

import com.aysel.paymentservice.event.PaymentCreatedEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

// Okuyan taraf (consumer) hata alınca ne yapılacağını belirler.
// Spring Boot bu DefaultErrorHandler bean'ini bulup @KafkaListener'lara kendisi bağlar.
@Configuration
public class KafkaConsumerErrorConfig {

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, PaymentCreatedEvent> kafkaTemplate) {
        // Tüm denemeler bitince olayı payment-created.DLT kanalına yazar.
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate);

        // 1000 ms arayla, ilk denemeden sonra 3 kez daha dene (toplam 4 deneme).
        FixedBackOff backOff = new FixedBackOff(1000L, 3L);

        return new DefaultErrorHandler(recoverer, backOff);
    }
}