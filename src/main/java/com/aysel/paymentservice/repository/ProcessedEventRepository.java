package com.aysel.paymentservice.repository;

import com.aysel.paymentservice.entity.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

// processed_events tablosuna erişim. Hazır metotlar yeterli:
// existsById(eventId) -> "bu olayı daha önce işledim mi?"
// save(...)           -> "işledim" diye deftere yaz
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}