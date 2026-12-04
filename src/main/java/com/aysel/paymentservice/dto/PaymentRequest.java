package com.aysel.paymentservice.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

// İstemcinin POST /payments isteğinin gövdesinde göndereceği veri
// Örnek JSON: { "amount": 150.50, "currency": "TRY" }
public record PaymentRequest(

        @NotNull(message = "amount is required")                        // boş (null) olamaz
        @Positive(message = "amount must be greater than zero")         // 0 ve negatif olamaz
        @Digits(integer = 17, fraction = 2, message = "amount can have at most 2 decimal places")  // virgülden sonra en fazla 2 basamak
        BigDecimal amount,

        @NotBlank(message = "currency is required")                     // boş ya da sadece boşluk olamaz
        @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be a 3-letter uppercase code, e.g. TRY")  // tam 3 büyük harf
        String currency
) {
}