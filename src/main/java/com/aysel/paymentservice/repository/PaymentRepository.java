package com.aysel.paymentservice.repository;

import com.aysel.paymentservice.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    // Metodu biz yazmıyoruz, sadece adını yazıyoruz.
    // Spring "findBy" + "IdempotencyKey" adından şu SQL'i kendisi üretir:
    //   select ... from payments where idempotency_key = ?
    // Ad, entity'deki alan adıyla (idempotencyKey) birebir aynı olmak zorunda
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
}