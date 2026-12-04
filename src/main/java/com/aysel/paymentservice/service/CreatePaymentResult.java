package com.aysel.paymentservice.service;

import com.aysel.paymentservice.entity.Payment;

// createPayment'in sonucu: ödeme + yeni oluşturuldu mu (true) yoksa daha önce vardı mı (false)
public record CreatePaymentResult(Payment payment, boolean created) {
}