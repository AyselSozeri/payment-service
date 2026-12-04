package com.aysel.paymentservice;

import com.aysel.paymentservice.entity.Payment;
import com.aysel.paymentservice.entity.PaymentStatus;
import com.aysel.paymentservice.repository.PaymentRepository;
import com.aysel.paymentservice.service.CreatePaymentResult;
import com.aysel.paymentservice.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

// Bütün uygulamayı (controller, service, JPA, Kafka) gerçek olarak ayağa kaldırır.
@SpringBootTest
// Aşağıdaki @Container alanlarını test başlarken açar, bitince kapatır.
@Testcontainers
class PaymentIntegrationTest {

    // Geçici PostgreSQL. @ServiceConnection: bağlantı adresini uygulamaya otomatik verir,
    // application.properties'teki localhost:5433 yerine bu kullanılır.
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    // Geçici Kafka (docker-compose'ta kullandığımız imajın aynısı)
    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void createPayment_isCompletedAsynchronouslyByKafkaConsumer() {
        CreatePaymentResult result = paymentService.createPayment("it-key-1", new BigDecimal("250.00"), "TRY");
        UUID paymentId = result.payment().getId();

        assertThat(result.created()).isTrue();

        // Consumer asenkron çalıştığı için en fazla 20 saniye boyunca durumu tekrar tekrar kontrol et
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            Payment payment = paymentRepository.findById(paymentId).orElseThrow();
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        });
    }

    @Test
    void createPayment_sameKeyTwice_createsOnlyOnePayment() {
        CreatePaymentResult first = paymentService.createPayment("it-key-2", new BigDecimal("100.00"), "TRY");
        CreatePaymentResult second = paymentService.createPayment("it-key-2", new BigDecimal("100.00"), "TRY");

        assertThat(first.created()).isTrue();
        assertThat(second.created()).isFalse();
        assertThat(second.payment().getId()).isEqualTo(first.payment().getId());
    }

    @Test
    void createPayment_concurrentRequestsWithSameKey_createsExactlyOnePayment() throws Exception {
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        // Başlama işareti: bütün thread'ler hazır olunca aynı anda başlasın
        CountDownLatch startSignal = new CountDownLatch(1);

        List<Future<CreatePaymentResult>> futures = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                startSignal.await();
                return paymentService.createPayment("it-key-3", new BigDecimal("75.00"), "TRY");
            }));
        }

        startSignal.countDown();

        Set<UUID> paymentIds = new HashSet<>();
        int createdCount = 0;
        for (Future<CreatePaymentResult> future : futures) {
            CreatePaymentResult result = future.get(30, TimeUnit.SECONDS);
            paymentIds.add(result.payment().getId());
            if (result.created()) {
                createdCount++;
            }
        }
        executor.shutdown();

        // 10 istekten tam 1'i ödemeyi oluşturmalı, hepsi aynı ödemeyi görmeli
        assertThat(createdCount).isEqualTo(1);
        assertThat(paymentIds).hasSize(1);
    }
}