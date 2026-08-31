package com.diovanimotta.circuitbreakerdemo.payment;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;

/**
 * Calls the external service (Service B) protected by a Resilience4j
 * circuit breaker. When the circuit is OPEN, calls fail fast straight to
 * {@link #fallback} without ever reaching the external service.
 */
@Component
public class PaymentClient {

    private static final Logger log = LoggerFactory.getLogger(PaymentClient.class);
    private static final String EXTERNAL_PAYMENT_URL = "http://localhost:8080/external/payments";

    private final RestClient restClient;

    public PaymentClient(RestClient.Builder restClientBuilder) {
        ClientHttpRequestFactory requestFactory = ClientHttpRequestFactories.get(
                ClientHttpRequestFactorySettings.DEFAULTS
                        .withConnectTimeout(Duration.ofSeconds(2))
                        .withReadTimeout(Duration.ofSeconds(2))
        );
        this.restClient = restClientBuilder.requestFactory(requestFactory).build();
    }

    @CircuitBreaker(name = "externalPayment", fallbackMethod = "fallback")
    public ChargeResult charge() {
        Map<?, ?> response = restClient.get()
                .uri(EXTERNAL_PAYMENT_URL)
                .retrieve()
                .body(Map.class);
        log.info("External payment call succeeded | response={}", response);
        return new ChargeResult("APPROVED", "charged via external service");
    }

    private ChargeResult fallback(Throwable throwable) {
        log.warn("External payment call failed, using fallback | reason={}", throwable.toString());
        return new ChargeResult("UNAVAILABLE", "external payment service is unavailable, try again later");
    }
}
