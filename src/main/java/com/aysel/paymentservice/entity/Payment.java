package com.aysel.paymentservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity                      // Bu sınıf bir veritabanı tablosuna karşılık gelir
@Table(name = "payments")    // Tablonun adı
public class Payment {

    @Id                                              // Primary key
    @GeneratedValue(strategy = GenerationType.UUID)  // Id'yi veritabanına kaydederken Hibernate rastgele UUID olarak üretir
    private UUID id;

    // Aynı isteğin iki kez kaydedilmesini engelleyecek anahtar (Adım 6'da kullanacağız)
    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    // Para tutarı: 19 basamak, 2'si virgülden sonra
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)  // Para birimi kodu: TRY, USD, EUR
    private String currency;

    @Enumerated(EnumType.STRING)           // Durumu "CREATED" gibi yazı olarak kaydet
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)  // Oluşturulduktan sonra değişmez
    private Instant createdAt;

    // JPA'nın nesneyi veritabanından okurken kullandığı boş constructor, bizim kodumuz kullanmayacak
    protected Payment() {
    }

    // Yeni ödeme oluştururken kullanacağımız constructor
    public Payment(String idempotencyKey, BigDecimal amount, String currency) {
        this.idempotencyKey = idempotencyKey;
        this.amount = amount;
        this.currency = currency;
        this.status = PaymentStatus.CREATED;  // Yeni ödeme hep CREATED ile başlar
        this.createdAt = Instant.now();       // Oluşturulma anı
    }

    public UUID getId() {
        return id;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
    // Ödemeyi tamamlandı durumuna geçirir.
// Sadece CREATED durumundaki ödeme tamamlanabilir; zaten COMPLETED/FAILED ise dokunmayız.
    public void markCompleted() {
        if (this.status == PaymentStatus.CREATED) {
            this.status = PaymentStatus.COMPLETED;
        }
    }
}