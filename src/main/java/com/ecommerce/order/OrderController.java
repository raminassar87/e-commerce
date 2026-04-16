package com.ecommerce.order;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderRepository orderRepository;
    private final com.ecommerce.payment.PaymentService paymentService;

    @GetMapping("/{orderId}")
    public ResponseEntity<Map<String, Object>> getOrder(@PathVariable Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
        return ResponseEntity.ok(Map.of(
                "orderId", order.getId(),
                "status", order.getStatus(),
                "totalAmount", order.getTotalAmount(),
                "createdAt", order.getCreatedAt()
        ));
    }

    @PostMapping("/{orderId}/payment/start")
    public ResponseEntity<Map<String, String>> startPayment(@PathVariable Long orderId) {
        String providerPaymentId = paymentService.initiatePayment(orderId);
        return ResponseEntity.ok(Map.of("providerPaymentId", providerPaymentId));
    }
}
