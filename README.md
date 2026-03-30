# Distributed E-Commerce Order Engine

A robust, menu-driven CLI application that simulates a real-world e-commerce backend engine — built in Java.

---

## Project Overview

This project simulates the backend of a large-scale e-commerce platform (like Amazon/Flipkart), handling:
- Multiple users with isolated carts
- Real-time inventory management with concurrency control
- Atomic order placement with transaction rollback
- Payment simulation with failure injection
- Fraud detection, audit logging, and event-driven architecture

---

## Features Implemented

| Task | Feature |
|------|---------|
| Task 1  | Product Management (add, view, unique IDs, no negative stock) |
| Task 2  | Multi-User Cart System (per-user isolated carts) |
| Task 3  | Real-Time Stock Reservation (prevents overselling) |
| Task 4  | Concurrency Simulation (per-product ReentrantLocks) |
| Task 5  | Order Placement Engine (atomic — all or nothing) |
| Task 6  | Payment Simulation (30% random failure) |
| Task 7  | Transaction Rollback (stock restored on payment failure) |
| Task 8  | Order State Machine (CREATED → PENDING_PAYMENT → PAID → SHIPPED → DELIVERED) |
| Task 9  | Discount & Coupon Engine (SAVE10, FLAT200, auto-discounts) |
| Task 10 | Inventory Alert System (low stock warnings, block if stock=0) |
| Task 11 | Order Management (view all, filter by user/status, search by ID) |
| Task 12 | Order Cancellation Engine (restore stock, edge case: can't cancel twice) |
| Task 13 | Return & Refund System (partial returns, stock restored, total updated) |
| Task 14 | Event-Driven System (ORDER_CREATED, PAYMENT_SUCCESS, INVENTORY_UPDATED) |
| Task 15 | Inventory Reservation Expiry (reserved stock released on cart clear) |
| Task 16 | Audit Logging System (immutable, timestamped logs) |
| Task 17 | Fraud Detection (3 orders/min rule, high-value order flagging) |
| Task 18 | Failure Injection System (toggle payment failures on/off) |
| Task 19 | Idempotency Handling (duplicate order prevention via cart hash key) |
| Task 20 | Microservice Simulation (ProductService, CartService, OrderService, PaymentService, AuditService) |

---

## Design Approach

### Architecture
The project follows a **service-oriented / microservice simulation** design:

```
Main.java
│
├── ProductService   — inventory, stock reservation, low-stock alerts
├── CartService      — per-user carts, coupon engine
├── OrderService     — order lifecycle, fraud detection, events, rollback
├── PaymentService   — payment simulation + failure injection
├── AuditService     — immutable audit log
│
├── models/          — Product, Cart, CartItem, Order, OrderItem, OrderStatus
└── cli/CLIMenu.java — interactive menu driver
```

### Concurrency
- **Per-product `ReentrantLock`** for stock reservation — only one thread can modify a product's stock at a time
- **Per-user cart lock** — safe multi-user cart operations
- **Per-order lock** — safe status transitions and returns
- Stock reservation happens at cart-add time, not order time — eliminating race conditions

### Transaction Safety (Task 7)
Order placement is atomic:
1. Validate cart
2. Create order (CREATED → PENDING_PAYMENT)
3. Process payment — if it fails → delete order + restore all stock
4. On success → deduct stock permanently + clear cart

### State Machine (Task 8)
```
CREATED → PENDING_PAYMENT → PAID → SHIPPED → DELIVERED
                         ↘ FAILED
              (any cancellable state) → CANCELLED
```
Invalid transitions are blocked at the enum level.

---

## Assumptions

- Stock is reserved immediately when items are added to cart (prevents overselling in concurrent scenarios)
- Payment has a 30% random failure rate to simulate real-world network/payment failures
- Fraud detection runs in-memory (would use Redis/DB in production)
- Reservation expiry (Task 15) is simulated by clearing reservations when cart is cleared or order is cancelled
- All data is in-memory (no database) — data resets on restart

---

## How to Run

### Prerequisites
- Java 11 or higher
- No external dependencies required

### Compile
```bash
# From project root
find src -name "*.java" > sources.txt
mkdir -p out
javac -d out @sources.txt
```

### Run
```bash
java -cp out com.ecommerce.Main
```

### CLI Menu Options
```
1.  Add Product
2.  View Products
3.  Add to Cart
4.  Remove from Cart
5.  View Cart
6.  Apply Coupon          (SAVE10 = 10% off | FLAT200 = Rs.200 off)
7.  Place Order
8.  Cancel Order
9.  View Orders
10. Low Stock Alert
11. Return Product
12. Simulate Concurrent Users
13. View Logs
14. Toggle Failure Mode   (forces payment to fail)
15. Switch User           (simulate multiple users)
16. Advance Order Status
17. View Event Queue
0.  Exit
```

### Quick Demo Flow
```
1. Option 2  → View seeded products
2. Option 3  → Add iPhone 15 (P001) qty=2 for USER_1
3. Option 5  → View cart
4. Option 6  → Apply coupon SAVE10
5. Option 7  → Place order
6. Option 9  → View orders
7. Option 15 → Switch to USER_2
8. Option 3  → Add same product → test concurrency
9. Option 12 → Simulate 5 concurrent users on 1 product
10. Option 13 → View full audit log
```

---

## Project Structure

```
src/main/java/com/ecommerce/
├── Main.java
├── models/
│   ├── Product.java
│   ├── Cart.java
│   ├── CartItem.java
│   ├── Order.java
│   ├── OrderItem.java
│   └── OrderStatus.java
├── services/
│   ├── ProductService.java
│   ├── CartService.java
│   ├── OrderService.java
│   ├── PaymentService.java
│   └── AuditService.java
└── cli/
    └── CLIMenu.java
```
