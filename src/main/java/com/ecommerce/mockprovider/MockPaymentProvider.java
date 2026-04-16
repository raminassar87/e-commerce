package com.ecommerce.mockprovider;

import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Simulates an external payment provider (in-process).
 * In a real system this would be an HTTP client to a third-party API.
 * Payment initiation returns a providerPaymentId. The outcome (confirm/fail)
 * is triggered separately via MockProviderController, mimicking an async webhook callback.
 */
@Service
public class MockPaymentProvider {

    /**
     * Simulates initiating a payment with the external provider.
     * Returns a unique providerPaymentId that the provider would use to identify this payment.
     */
    public String initiatePayment(Long orderId) {
        // In reality: HTTP POST to provider API, receive a transaction/payment ID
        return "mock-" + orderId + "-" + UUID.randomUUID();
    }
}
