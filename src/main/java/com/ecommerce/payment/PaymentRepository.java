package com.ecommerce.payment;

import com.ecommerce.order.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByProviderPaymentId(String providerPaymentId);

    boolean existsByOrderAndStatus(Order order, PaymentStatus status);
}
