package com.diovanimotta.circuitbreakerdemo.external;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Simulates the external service (Service B) protected by the circuit
 * breaker. Its behavior is controlled in-memory via {@link #setMode} so the
 * demo script can flip it between healthy and failing without restarting
 * the app.
 */
@RestController
public class ExternalPaymentController {

    private static final Logger log = LoggerFactory.getLogger(ExternalPaymentController.class);

    private final AtomicReference<ExternalMode> mode = new AtomicReference<>(ExternalMode.OK);

    @GetMapping("/external/payments")
    public Map<String, String> charge() {
        ExternalMode current = mode.get();
        log.info("External payment call received | mode={}", current);

        return switch (current) {
            case OK -> Map.of("status", "APPROVED");
            case FAILING -> throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "external payment service is down");
            case SLOW -> {
                sleepUninterruptibly(5, TimeUnit.SECONDS);
                yield Map.of("status", "APPROVED");
            }
        };
    }

    @PostMapping("/external/mode")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setMode(@RequestBody ModeRequest request) {
        mode.set(request.mode());
        log.info("External payment mode changed to {}", request.mode());
    }

    @GetMapping("/external/mode")
    public Map<String, ExternalMode> getMode() {
        return Map.of("mode", mode.get());
    }

    private static void sleepUninterruptibly(long duration, TimeUnit unit) {
        try {
            unit.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public record ModeRequest(ExternalMode mode) {
    }
}
