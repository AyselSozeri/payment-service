package com.aysel.paymentservice.entity;

// Bir ödemenin alabileceği durumlar
public enum PaymentStatus {
    CREATED,    // ödeme oluşturuldu
    COMPLETED,  // ödeme tamamlandı
    FAILED      // ödeme başarısız oldu
}