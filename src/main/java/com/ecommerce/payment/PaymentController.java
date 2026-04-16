package com.ecommerce.payment;

import com.ecommerce.payment.dto.WebhookRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /**
     * Webhook endpoint called by the payment provider (or mock provider)
     * to notify the outcome of a payment.
     */
    @PostMapping("/webhook")
    public ResponseEntity<Map<String, String>> handleWebhook(
            @Valid @RequestBody WebhookRequest request) {
        log.info("Received webhook: providerPaymentId={}, result={}", request.providerPaymentId(), request.result());
        paymentService.handleWebhook(request);
        return ResponseEntity.ok(Map.of("status", "processed"));
    }
}
