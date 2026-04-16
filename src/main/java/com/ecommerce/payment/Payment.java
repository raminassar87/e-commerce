package com.ecommerce.payment;

import com.ecommerce.order.Order;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "payments")
@Getter
@Setter
@NoArgsConstructor
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(nullable = false, unique = true)
    private String providerPaymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status = PaymentStatus.INITIATED;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Payment(Order order, String providerPaymentId) {
        this.order = order;
        this.providerPaymentId = providerPaymentId;
    }

    public boolean isTerminal() {
        return PaymentStatus.CONFIRMED.equals(this.status) || PaymentStatus.FAILED.equals(this.status);
    }
}
