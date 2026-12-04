// src/main/java/com/aysel/paymentservice/repository/OutboxEventRepository.java
package com.aysel.paymentservice.repository;

import com.aysel.paymentservice.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    // Henuz gonderilmemis (publishedAt bos) olaylari, en eskiden baslayarak en fazla 50 tane getirir.
    // Metodun adi sorguyu tarif ediyor, Spring bunu okuyup SQL'i kendisi yazar:
    //   Top50                -> en fazla 50 satir
    //   PublishedAtIsNull    -> published_at bos olanlar
    //   OrderByCreatedAtAsc  -> olusturulma zamanina gore eskiden yeniye
    List<OutboxEvent> findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
}