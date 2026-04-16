package com.ecommerce;

import com.ecommerce.order.OrderRepository;
import com.ecommerce.order.OrderStatus;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PaymentWebhookIdempotencyTest {

    @Autowired
    WebApplicationContext webApplicationContext;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    OrderRepository orderRepository;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    @DisplayName("Duplicate webhook for same payment is a no-op — order state updated only once")
    void duplicateWebhookIsIdempotent() throws Exception {

        // Setup: create cart -> add item -> checkout -> start payment
        MvcResult cartResult = mockMvc.perform(post("/carts"))
                .andExpect(status().isCreated()).andReturn();
        Long cartId = objectMapper.readTree(cartResult.getResponse().getContentAsString()).get("cartId").asLong();

        mockMvc.perform(post("/carts/{id}/items", cartId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"productId":"PROD-2","quantity":1,"price":99.00}
                        """));

        MvcResult checkoutResult = mockMvc.perform(post("/carts/{id}/checkout", cartId))
                .andExpect(status().isCreated()).andReturn();
        Long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("orderId").asLong();

        MvcResult paymentResult = mockMvc.perform(post("/orders/{id}/payment/start", orderId))
                .andExpect(status().isOk()).andReturn();
        String providerPaymentId = objectMapper.readTree(paymentResult.getResponse().getContentAsString())
                .get("providerPaymentId").asText();

        String webhookBody = String.format("""
                {"providerPaymentId":"%s","result":"CONFIRMED"}
                """, providerPaymentId);

        // First webhook call — should succeed and transition order to PAID
        mockMvc.perform(post("/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody))
                .andExpect(status().isOk());

        assertThat(orderRepository.findById(orderId).get().getStatus()).isEqualTo(OrderStatus.PAID);

        // Second webhook call (duplicate) — should be a no-op, still return 200
        mockMvc.perform(post("/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody))
                .andExpect(status().isOk());

        // Order remains PAID — not double-processed
        assertThat(orderRepository.findById(orderId).get().getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    @DisplayName("Cannot start payment when one is already active (INITIATED)")
    void noDuplicateActivePayment() throws Exception {

        MvcResult cartResult = mockMvc.perform(post("/carts"))
                .andExpect(status().isCreated()).andReturn();
        Long cartId = objectMapper.readTree(cartResult.getResponse().getContentAsString()).get("cartId").asLong();

        mockMvc.perform(post("/carts/{id}/items", cartId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"productId":"PROD-3","quantity":1,"price":10.00}
                        """));

        MvcResult checkoutResult = mockMvc.perform(post("/carts/{id}/checkout", cartId))
                .andExpect(status().isCreated()).andReturn();
        Long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("orderId").asLong();

        // First payment start
        mockMvc.perform(post("/orders/{id}/payment/start", orderId))
                .andExpect(status().isOk());

        // Second payment start for same order (still PENDING_PAYMENT with INITIATED payment) → should conflict
        mockMvc.perform(post("/orders/{id}/payment/start", orderId))
                .andExpect(status().isConflict());
    }
}
