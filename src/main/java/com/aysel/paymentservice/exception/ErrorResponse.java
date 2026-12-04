package com.aysel.paymentservice.exception;

import java.time.Instant;
import java.util.List;

// Hata durumunda istemciye döneceğimiz standart cevap
public record ErrorResponse(
        Instant timestamp,     // hatanın oluştuğu an
        int status,            // HTTP durum kodu (400 gibi)
        String message,        // kısa açıklama
        List<String> details   // ayrıntılar (hangi alan neden hatalı)
) {
}