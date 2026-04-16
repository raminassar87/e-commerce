package com.ecommerce.cart;

import com.ecommerce.cart.dto.AddItemRequest;
import com.ecommerce.order.Order;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/carts")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @PostMapping
    public ResponseEntity<Map<String, Long>> createCart() {
        Cart cart = cartService.createCart();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("cartId", cart.getId()));
    }

    @PostMapping("/{cartId}/items")
    public ResponseEntity<Map<String, Object>> addItem(
            @PathVariable Long cartId,
            @Valid @RequestBody AddItemRequest request) {
        Cart cart = cartService.addItem(cartId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "cartId", cart.getId(),
                        "itemCount", cart.getItems().size()
                ));
    }

    @PostMapping("/{cartId}/checkout")
    public ResponseEntity<Map<String, Object>> checkout(@PathVariable Long cartId) {
        Order order = cartService.checkout(cartId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "orderId", order.getId(),
                        "status", order.getStatus(),
                        "totalAmount", order.getTotalAmount()
                ));
    }
}
