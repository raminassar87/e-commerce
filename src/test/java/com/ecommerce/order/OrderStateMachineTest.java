package com.ecommerce.order;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderStateMachineTest {

    // --- Valid transitions ---

    @Test
    @DisplayName("CREATED -> PENDING_PAYMENT is valid")
    void createdToPendingPayment() {
        assertThatCode(() -> OrderStateMachine.validateTransition(OrderStatus.CREATED, OrderStatus.PENDING_PAYMENT))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("CREATED -> CANCELLED is valid")
    void createdToCancelled() {
        assertThatCode(() -> OrderStateMachine.validateTransition(OrderStatus.CREATED, OrderStatus.CANCELLED))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("PENDING_PAYMENT -> PAID is valid")
    void pendingPaymentToPaid() {
        assertThatCode(() -> OrderStateMachine.validateTransition(OrderStatus.PENDING_PAYMENT, OrderStatus.PAID))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("PENDING_PAYMENT -> PAYMENT_FAILED is valid")
    void pendingPaymentToFailed() {
        assertThatCode(() -> OrderStateMachine.validateTransition(OrderStatus.PENDING_PAYMENT, OrderStatus.PAYMENT_FAILED))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("PENDING_PAYMENT -> CANCELLED is valid")
    void pendingPaymentToCancelled() {
        assertThatCode(() -> OrderStateMachine.validateTransition(OrderStatus.PENDING_PAYMENT, OrderStatus.CANCELLED))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("PAYMENT_FAILED -> PENDING_PAYMENT is valid (retry)")
    void paymentFailedToPendingPayment() {
        assertThatCode(() -> OrderStateMachine.validateTransition(OrderStatus.PAYMENT_FAILED, OrderStatus.PENDING_PAYMENT))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("PAYMENT_FAILED -> CANCELLED is valid")
    void paymentFailedToCancelled() {
        assertThatCode(() -> OrderStateMachine.validateTransition(OrderStatus.PAYMENT_FAILED, OrderStatus.CANCELLED))
                .doesNotThrowAnyException();
    }

    // --- Invalid transitions ---

    @Test
    @DisplayName("CREATED -> PAID is invalid (must go through PENDING_PAYMENT)")
    void createdToPaidIsInvalid() {
        assertThatThrownBy(() -> OrderStateMachine.validateTransition(OrderStatus.CREATED, OrderStatus.PAID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CREATED")
                .hasMessageContaining("PAID");
    }

    @Test
    @DisplayName("CREATED -> PAYMENT_FAILED is invalid")
    void createdToPaymentFailedIsInvalid() {
        assertThatThrownBy(() -> OrderStateMachine.validateTransition(OrderStatus.CREATED, OrderStatus.PAYMENT_FAILED))
                .isInstanceOf(IllegalStateException.class);
    }

    // --- Terminal states reject all transitions ---

    @Test
    @DisplayName("PAID is terminal — no transitions allowed")
    void paidIsTerminal() {
        for (OrderStatus target : OrderStatus.values()) {
            assertThatThrownBy(() -> OrderStateMachine.validateTransition(OrderStatus.PAID, target))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    @DisplayName("CANCELLED is terminal — no transitions allowed")
    void cancelledIsTerminal() {
        for (OrderStatus target : OrderStatus.values()) {
            assertThatThrownBy(() -> OrderStateMachine.validateTransition(OrderStatus.CANCELLED, target))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    @DisplayName("canTransition returns false for invalid transition")
    void canTransitionReturnsFalse() {
        assert !OrderStateMachine.canTransition(OrderStatus.PAID, OrderStatus.CREATED);
        assert !OrderStateMachine.canTransition(OrderStatus.CREATED, OrderStatus.PAID);
    }

    @Test
    @DisplayName("canTransition returns true for valid transition")
    void canTransitionReturnsTrue() {
        assert OrderStateMachine.canTransition(OrderStatus.CREATED, OrderStatus.PENDING_PAYMENT);
        assert OrderStateMachine.canTransition(OrderStatus.PENDING_PAYMENT, OrderStatus.PAID);
        assert OrderStateMachine.canTransition(OrderStatus.PAYMENT_FAILED, OrderStatus.PENDING_PAYMENT);
    }
}
