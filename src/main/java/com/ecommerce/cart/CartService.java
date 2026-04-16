package com.ecommerce.cart;

import com.ecommerce.cart.dto.AddItemRequest;
import com.ecommerce.order.Order;
import com.ecommerce.order.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final OrderRepository orderRepository;

    @Transactional
    public Cart createCart() {
        return cartRepository.save(new Cart());
    }

    @Transactional
    public Cart addItem(Long cartId, AddItemRequest request) {
        Cart cart = getCartOrThrow(cartId);
        if (!cart.isOpen()) {
            throw new IllegalStateException("Cannot add items to a checked-out cart");
        }
        CartItem item = new CartItem(cart, request.productId(), request.quantity(), request.price());
        cart.getItems().add(item);
        return cartRepository.save(cart);
    }

    @Transactional
    public Order checkout(Long cartId) {
        Cart cart = getCartOrThrow(cartId);
        if (!cart.isOpen()) {
            throw new IllegalStateException("Cart is already checked out");
        }
        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("Cannot checkout an empty cart");
        }

        cart.setStatus(CartStatus.CHECKED_OUT);
        cartRepository.save(cart);

        BigDecimal total = cart.getItems().stream()
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = new Order(cart, total);
        return orderRepository.save(order);
    }

    private Cart getCartOrThrow(Long cartId) {
        return cartRepository.findById(cartId)
                .orElseThrow(() -> new IllegalArgumentException("Cart not found: " + cartId));
    }
}
