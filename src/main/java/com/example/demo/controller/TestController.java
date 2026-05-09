package com.example.demo.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TestController {

    @GetMapping("/public")
    public String publicEndpoint() {
        String mensagem = "Oi tudo bem. "; 
        return "Endpoint publico funcionando." + String.format("%s" , mensagem);
    }

    @GetMapping("/secure")
    public String secureEndpoint() {
        return "Endpoint protegido funcionando";
    }
}