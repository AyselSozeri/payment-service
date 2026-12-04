package com.aysel.paymentservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

// Uygulama açılırken Kafka'da gerekli kanalları (topic) oluşturur.
@Configuration
public class KafkaTopicConfig {

    public static final String PAYMENT_CREATED_TOPIC = "payment-created";

    // Başarısız olan olayların gideceği kanal.
    // Spring'in varsayılan adlandırması: asıl kanal adı + ".DLT"
    public static final String PAYMENT_CREATED_DLT = PAYMENT_CREATED_TOPIC + "-dlt";
    @Bean
    public NewTopic paymentCreatedTopic() {
        return TopicBuilder.name(PAYMENT_CREATED_TOPIC)
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic paymentCreatedDltTopic() {
        return TopicBuilder.name(PAYMENT_CREATED_DLT)
                .partitions(1)
                .replicas(1)
                .build();
    }
}