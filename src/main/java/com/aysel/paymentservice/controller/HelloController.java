package com.aysel.paymentservice.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// Bu sınıf HTTP isteklerini karşılar ve dönen değeri direkt cevap olarak yazar ([ApiController] gibi)
@RestController
public class HelloController {

    // GET http://localhost:8080/hello isteği gelince bu metot çalışır ([HttpGet("hello")] gibi)
    @GetMapping("/hello")
    public String hello() {
        // Dönen yazı HTTP cevabının gövdesi (body) olur
        return "Hello, Payment Service!";
    }
}