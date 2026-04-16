package com.ecommerce.payment;

import com.ecommerce.mockprovider.MockPaymentProvider;
import com.ecommerce.order.Order;
import com.ecommerce.order.OrderRepository;
import com.ecommerce.order.OrderStateMachine;
import com.ecommerce.order.OrderStatus;
import com.ecommerce.payment.dto.WebhookRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final MockPaymentProvider mockPaymentProvider;

    @Transactional
    public String initiatePayment(Long orderId) {
        Order order = orderRepository.findByIdWithLock(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        // Only CREATED or PAYMENT_FAILED orders can start a new payment
        if (order.getStatus() != OrderStatus.CREATED && order.getStatus() != OrderStatus.PAYMENT_FAILED) {
            throw new IllegalStateException(
                    "Cannot initiate payment for order in status: " + order.getStatus());
        }

        // Prevent duplicate active payments
        if (paymentRepository.existsByOrderAndStatus(order, PaymentStatus.INITIATED)) {
            throw new IllegalStateException("An active payment already exists for order: " + orderId);
        }

        String providerPaymentId = mockPaymentProvider.initiatePayment(orderId);

        Payment payment = new Payment(order, providerPaymentId);
        paymentRepository.save(payment);

        OrderStateMachine.validateTransition(order.getStatus(), OrderStatus.PENDING_PAYMENT);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        orderRepository.save(order);

        log.info("Payment initiated for order {}: providerPaymentId={}", orderId, providerPaymentId);
        return providerPaymentId;
    }

    @Transactional
    public void handleWebhook(WebhookRequest request) {
        Payment payment = paymentRepository.findByProviderPaymentId(request.providerPaymentId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found: " + request.providerPaymentId()));

        // Idempotency: if already in a terminal state, skip processing
        if (payment.isTerminal()) {
            log.info("Webhook ignored (idempotent): payment {} already in status {}",
                    request.providerPaymentId(), payment.getStatus());
            return;
        }

        Order order = orderRepository.findByIdWithLock(payment.getOrder().getId())
                .orElseThrow(() -> new IllegalStateException("Order missing for payment"));

        switch (request.result()) {
            case CONFIRMED -> {
                payment.setStatus(PaymentStatus.CONFIRMED);
                OrderStateMachine.validateTransition(order.getStatus(), OrderStatus.PAID);
                order.setStatus(OrderStatus.PAID);
                log.info("Payment confirmed for order {}", order.getId());
            }
            case FAILED -> {
                payment.setStatus(PaymentStatus.FAILED);
                OrderStateMachine.validateTransition(order.getStatus(), OrderStatus.PAYMENT_FAILED);
                order.setStatus(OrderStatus.PAYMENT_FAILED);
                log.info("Payment failed for order {}", order.getId());
            }
        }

        paymentRepository.save(payment);
        orderRepository.save(order);
    }
}
