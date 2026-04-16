package com.ecommerce;

import com.ecommerce.order.OrderRepository;
import com.ecommerce.order.OrderStatus;
import com.ecommerce.payment.PaymentRepository;
import com.ecommerce.payment.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CartCheckoutHappyPathTest {

    @Autowired
    WebApplicationContext webApplicationContext;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    PaymentRepository paymentRepository;

    @Autowired
    ObjectMapper objectMapper;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    @DisplayName("Full happy path: create cart -> add item -> checkout -> start payment -> confirm -> order is PAID")
    void fullHappyPath() throws Exception {

        // 1. Create cart
        MvcResult cartResult = mockMvc.perform(post("/carts"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cartId").isNumber())
                .andReturn();

        Long cartId = objectMapper.readTree(cartResult.getResponse().getContentAsString())
                .get("cartId").asLong();

        // 2. Add item
        mockMvc.perform(post("/carts/{cartId}/items", cartId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"PROD-1","quantity":2,"price":49.99}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemCount").value(1));

        // 3. Checkout
        MvcResult checkoutResult = mockMvc.perform(post("/carts/{cartId}/checkout", cartId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").isNumber())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andReturn();

        Long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString())
                .get("orderId").asLong();

        // 4. Start payment
        MvcResult paymentResult = mockMvc.perform(post("/orders/{orderId}/payment/start", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providerPaymentId").isString())
                .andReturn();

        String providerPaymentId = objectMapper.readTree(paymentResult.getResponse().getContentAsString())
                .get("providerPaymentId").asText();

        // Verify order is now PENDING_PAYMENT
        assertThat(orderRepository.findById(orderId).get().getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);

        // 5. Confirm payment via mock provider
        mockMvc.perform(post("/mock-provider/payments/{id}/confirm", providerPaymentId))
                .andExpect(status().isOk());

        // 6. Verify order is PAID
        assertThat(orderRepository.findById(orderId).get().getStatus())
                .isEqualTo(OrderStatus.PAID);

        // Verify payment is CONFIRMED
        assertThat(paymentRepository.findByProviderPaymentId(providerPaymentId).get().getStatus())
                .isEqualTo(PaymentStatus.CONFIRMED);
    }
}
