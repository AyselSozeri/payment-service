// src/main/java/com/aysel/paymentservice/event/OutboxPublisher.java
package com.aysel.paymentservice.event;

import com.aysel.paymentservice.entity.OutboxEvent;
import com.aysel.paymentservice.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
@EnableScheduling   // @Scheduled ile isaretli metotlarin otomatik calismasini acar
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, PaymentCreatedEvent> kafkaTemplate;
    private final JsonMapper jsonMapper;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository,
                           KafkaTemplate<String, PaymentCreatedEvent> kafkaTemplate,
                           JsonMapper jsonMapper) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
    }

    // Bir tur bitince 1 saniye bekler, sonra tekrar calisir.
    // @Transactional: markPublished ile yaptigimiz degisiklik metot bitince veritabanina yazilir.
    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();

        for (OutboxEvent outboxEvent : pending) {
            try {
                // Outbox'taki JSON yaziyi tekrar olay nesnesine cevir
                PaymentCreatedEvent event = jsonMapper.readValue(outboxEvent.getPayload(), PaymentCreatedEvent.class);

                // Kafka'ya gonder ve cevabini (en fazla 5 saniye) BEKLE.
                // Hata olursa get() exception firlatir ve asagidaki catch'e dusuruz.
                kafkaTemplate.send(outboxEvent.getTopic(), outboxEvent.getAggregateId().toString(), event)
                        .get(5, TimeUnit.SECONDS);

                // Buraya geldiysek Kafka mesaji aldi: satiri "gonderildi" yap
                outboxEvent.markPublished();
                log.info("Outbox event published: outboxId={}, paymentId={}",
                        outboxEvent.getId(), outboxEvent.getAggregateId());

            } catch (Exception e) {
                // Satiri isaretlemiyoruz, bir sonraki turda tekrar denenecek.
                // Sirayi bozmamak icin bu turu burada bitiriyoruz.
                log.warn("Outbox event could not be published, will retry: outboxId={}",
                        outboxEvent.getId(), e);
                return;
            }
        }
    }
}