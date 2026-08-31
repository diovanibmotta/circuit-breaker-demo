package com.diovanimotta.circuitbreakerdemo.payment;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class PaymentController {

    private final PaymentClient paymentClient;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    public PaymentController(PaymentClient paymentClient, CircuitBreakerRegistry circuitBreakerRegistry) {
        this.paymentClient = paymentClient;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
    }

    @GetMapping("/payments/charge")
    public ChargeResult charge() {
        return paymentClient.charge();
    }

    @GetMapping("/payments/circuit-state")
    public Map<String, String> circuitState() {
        CircuitBreaker.State state = circuitBreakerRegistry.circuitBreaker("externalPayment").getState();
        return Map.of("circuitBreaker", "externalPayment", "state", state.name());
    }
}
