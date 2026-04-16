package com.ecommerce.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record WebhookRequest(
        @NotBlank String providerPaymentId,
        @NotNull WebhookResult result
) {
    public enum WebhookResult {
        CONFIRMED,
        FAILED
    }
}
