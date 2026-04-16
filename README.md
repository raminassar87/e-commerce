# Cart Checkout + Mock Payment System

A Spring Boot backend implementing cart management, order state machine, and payment processing with idempotency guarantees.

---

## Tech Stack

- **Java 21**, **Spring Boot 4.0.5**
- **Spring Data JPA** + **H2** (in-memory database)
- **Spring Web MVC**
- **Lombok**

---

## Setup & Run

```bash
# Requires Java 21
JAVA_HOME=/path/to/java21 mvn spring-boot:run
```

The app starts on **http://localhost:8080**

**H2 Console** (inspect DB live): http://localhost:8080/h2-console
- JDBC URL: `jdbc:h2:mem:ecommercedb`
- Username: `sa`, Password: *(empty)*

---

## Running Tests

```bash
JAVA_HOME=/path/to/java21 mvn test
```

17 tests across 3 test classes:
- `OrderStateMachineTest` — unit tests for all state transitions (11 tests)
- `CartCheckoutHappyPathTest` — full end-to-end flow integration test
- `PaymentWebhookIdempotencyTest` — idempotency + duplicate payment guard tests

---

## API Reference

### Cart

```
POST /carts
```
Create a new cart.

```json
// Response 201
{ "cartId": 1 }
```

---

```
POST /carts/{cartId}/items
Content-Type: application/json

{ "productId": "PROD-1", "quantity": 2, "price": 49.99 }
```
Add an item to a cart. Cart must be in `OPEN` status.

```json
// Response 201
{ "cartId": 1, "itemCount": 1 }
```

---

```
POST /carts/{cartId}/checkout
```
Locks the cart and creates an Order in `CREATED` state.

```json
// Response 201
{ "orderId": 1, "status": "CREATED", "totalAmount": 99.98 }
```

---

### Orders

```
GET /orders/{orderId}
```
Get current order status.

---

```
POST /orders/{orderId}/payment/start
```
Initiate payment for an order in `CREATED` or `PAYMENT_FAILED` state.
Returns the `providerPaymentId` to track this payment.

```json
// Response 200
{ "providerPaymentId": "mock-1-a3f2..." }
```

---

### Payments (Webhook)

```
POST /payments/webhook
Content-Type: application/json

{ "providerPaymentId": "mock-1-a3f2...", "result": "CONFIRMED" }
```
Called by the payment provider when a payment outcome is known.
`result` is either `CONFIRMED` or `FAILED`.
**Idempotent** — safe to call multiple times with the same payload.

---

### Mock Provider (Development Only)

Simulates the external payment provider triggering callbacks.

```
POST /mock-provider/payments/{providerPaymentId}/confirm
POST /mock-provider/payments/{providerPaymentId}/fail
```

---

## End-to-End Flow (curl)

```bash
# 1. Create cart
curl -X POST http://localhost:8080/carts
# → { "cartId": 1 }

# 2. Add item
curl -X POST http://localhost:8080/carts/1/items \
  -H "Content-Type: application/json" \
  -d '{"productId":"PROD-1","quantity":2,"price":49.99}'

# 3. Checkout
curl -X POST http://localhost:8080/carts/1/checkout
# → { "orderId": 1, "status": "CREATED", "totalAmount": 99.98 }

# 4. Start payment
curl -X POST http://localhost:8080/orders/1/payment/start
# → { "providerPaymentId": "mock-1-abc123..." }

# 5. Trigger payment confirmation (mock provider)
curl -X POST http://localhost:8080/mock-provider/payments/mock-1-abc123.../confirm

# 6. Verify order is PAID
curl http://localhost:8080/orders/1
# → { "orderId": 1, "status": "PAID", ... }
```

---

## Architecture Decisions

### Order State Machine

Implemented as a static utility class (`OrderStateMachine`) with an `EnumMap` of valid transitions.
Calling `validateTransition(from, to)` throws `IllegalStateException` for any invalid move.

```
CREATED ──────────────────────────────────────── CANCELLED
   │                                                  ▲
   ▼                                                  │
PENDING_PAYMENT ──── PAYMENT_FAILED ─────────────────┤
   │                      │
   ▼                      └──► PENDING_PAYMENT (retry)
  PAID
```

**Why a static utility rather than a Spring State Machine library?**
The state set is small and fixed. Adding a library dependency would increase complexity with no benefit here.

### Idempotency

Each `Payment` record stores a `providerPaymentId` (unique constraint in DB).
The webhook handler checks `payment.isTerminal()` before processing:
- If already `CONFIRMED` or `FAILED` → return 200 immediately (no-op)
- Concurrent duplicate webhooks are protected by `@Transactional` + optimistic locking (`@Version` on `Order`)

### Preventing Duplicate Active Payments

Before creating a new payment, `PaymentRepository.existsByOrderAndStatus(order, INITIATED)` is checked.
If a payment is already `INITIATED` for this order, the request is rejected with `409 Conflict`.

### Optimistic Locking

`Order` has a `@Version` field. Any concurrent update will fail with an `OptimisticLockException`,
preventing race conditions where two webhooks try to update the same order simultaneously.

### Mock Payment Provider

`MockPaymentProvider` is a Spring `@Service` that generates a UUID-based `providerPaymentId`.
It is cleanly separated in the `mockprovider` package and simulates what would be an HTTP call to a real provider.
`MockProviderController` exposes `/mock-provider/...` endpoints to manually trigger payment outcomes during demos.
In production, this package would be deleted and replaced with an HTTP client.

---

## Assumptions

1. No authentication is required (assessment focuses on business logic).
2. Product inventory/catalog management is out of scope — items are added by productId + price as provided by the client.
3. H2 in-memory database is used for simplicity; a production setup would use PostgreSQL.
4. A cart can only be checked out once; re-checkout is rejected.
5. After a `PAYMENT_FAILED`, the customer can retry via `POST /orders/{id}/payment/start` again.
