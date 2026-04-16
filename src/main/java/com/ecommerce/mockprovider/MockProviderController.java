package com.ecommerce.mockprovider;

import com.ecommerce.payment.PaymentService;
import com.ecommerce.payment.dto.WebhookRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Mock payment provider controller.
 * Simulates the external payment provider triggering webhook callbacks.
 * This would NOT exist in production — it's here to manually drive payment outcomes
 * during development/demo without needing a real external provider.
 */
@Slf4j
@RestController
@RequestMapping("/mock-provider/payments")
@RequiredArgsConstructor
public class MockProviderController {

    private final PaymentService paymentService;

    @PostMapping("/{providerPaymentId}/confirm")
    public ResponseEntity<Map<String, String>> confirm(@PathVariable String providerPaymentId) {
        log.info("[MockProvider] Triggering CONFIRMED for payment {}", providerPaymentId);
        WebhookRequest request = new WebhookRequest(providerPaymentId, WebhookRequest.WebhookResult.CONFIRMED);
        paymentService.handleWebhook(request);
        return ResponseEntity.ok(Map.of("triggered", "CONFIRMED"));
    }

    @PostMapping("/{providerPaymentId}/fail")
    public ResponseEntity<Map<String, String>> fail(@PathVariable String providerPaymentId) {
        log.info("[MockProvider] Triggering FAILED for payment {}", providerPaymentId);
        WebhookRequest request = new WebhookRequest(providerPaymentId, WebhookRequest.WebhookResult.FAILED);
        paymentService.handleWebhook(request);
        return ResponseEntity.ok(Map.of("triggered", "FAILED"));
    }
}
