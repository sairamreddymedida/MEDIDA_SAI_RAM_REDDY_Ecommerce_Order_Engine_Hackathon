package com.ecommerce.services;

import com.ecommerce.models.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Task 5:  Order Placement Engine (atomic)
 * Task 7:  Transaction Rollback System
 * Task 8:  Order State Machine
 * Task 11: Order Management
 * Task 12: Order Cancellation Engine
 * Task 13: Return & Refund System
 * Task 14: Event-Driven System
 * Task 15: Inventory Reservation Expiry
 * Task 17: Fraud Detection System
 * Task 19: Idempotency Handling
 */
public class OrderService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Map<String, Order>     orders         = new LinkedHashMap<>();
    private final Map<String, ReentrantLock> orderLocks = new ConcurrentHashMap<>();
    private final ReentrantLock          globalLock     = new ReentrantLock();
    private final List<String>           eventQueue     = Collections.synchronizedList(new ArrayList<>());

    // Idempotency: track in-flight order keys (userId+cartHash)
    private final Set<String>            pendingKeys    = Collections.synchronizedSet(new HashSet<>());

    // Fraud detection: userId -> list of order timestamps
    private final Map<String, List<Long>> orderTimes   = new ConcurrentHashMap<>();

    private final ProductService productSvc;
    private final CartService    cartSvc;
    private final PaymentService paymentSvc;
    private final AuditService   audit;

    public OrderService(ProductService productSvc, CartService cartSvc,
                        PaymentService paymentSvc, AuditService audit) {
        this.productSvc = productSvc;
        this.cartSvc    = cartSvc;
        this.paymentSvc = paymentSvc;
        this.audit      = audit;
    }

    // ------------------------------------------------------------------ //
    // Task 5: Order Placement Engine — Atomic (all or nothing)            //
    // Task 7: Transaction Rollback                                         //
    // Task 14: Event-Driven                                                //
    // Task 17: Fraud Detection                                             //
    // Task 19: Idempotency                                                 //
    // ------------------------------------------------------------------ //
    public String placeOrder(String userId) {
        Cart cart = cartSvc.getCart(userId);
        if (cart.isEmpty()) {
            System.out.println("  ERROR: Cart is empty.");
            return null;
        }

        // Task 19: Idempotency — build a key from userId + cart contents
        String idempotencyKey = userId + ":" + buildCartHash(cart);
        if (!pendingKeys.add(idempotencyKey)) {
            System.out.println("  ERROR: Duplicate order request detected (idempotency). Please wait.");
            return null;
        }

        try {
            return doPlaceOrder(userId, cart, idempotencyKey);
        } finally {
            pendingKeys.remove(idempotencyKey);
        }
    }

    private String doPlaceOrder(String userId, Cart cart, String idempotencyKey) {
        // Task 17: Fraud detection
        boolean flagged = checkFraud(userId, cart.getTotal());

        // Build order items snapshot
        List<OrderItem> items = new ArrayList<>();
        for (CartItem ci : cart.getItems().values())
            items.add(new OrderItem(ci.getProductId(), ci.getProductName(), ci.getQuantity(), ci.getUnitPrice()));

        String orderId = "ORD-" + System.currentTimeMillis();
        Order order = new Order(orderId, userId, items,
                cart.getSubtotal(), cart.getDiscountAmount(), cart.getTotal(),
                OrderStatus.CREATED, cart.getCouponCode());

        // Save & transition to PENDING_PAYMENT
        globalLock.lock();
        try {
            orders.put(orderId, order);
            orderLocks.put(orderId, new ReentrantLock());
        } finally { globalLock.unlock(); }

        order.transitionTo(OrderStatus.PENDING_PAYMENT);
        audit.log(userId, "Order created: " + orderId + " total=Rs." + String.format("%.2f", order.getTotal()));
        publishEvent("ORDER_CREATED", "orderId=" + orderId + " userId=" + userId);

        // Task 6 + 7: Process payment; rollback on failure
        System.out.println("  Processing payment for order " + orderId + "...");
        boolean paid = paymentSvc.processPayment(orderId, order.getTotal());

        if (!paid) {
            // Task 7: Rollback — restore stock, delete order
            for (OrderItem oi : items) {
                productSvc.restoreStock(oi.getProductId(), oi.getQuantity());
            }
            order.transitionTo(OrderStatus.FAILED);
            audit.log(userId, "Order FAILED + rollback: " + orderId);
            publishEvent("PAYMENT_FAILED", "orderId=" + orderId);
            System.out.println("  ERROR: Payment failed. Order rolled back, stock restored.");
            return null;
        }

        // Deduct stock permanently
        for (OrderItem oi : items) {
            productSvc.deductStock(oi.getProductId(), oi.getQuantity());
        }
        order.transitionTo(OrderStatus.PAID);
        cartSvc.clearCart(userId);

        publishEvent("PAYMENT_SUCCESS", "orderId=" + orderId + " amount=Rs." + String.format("%.2f", order.getTotal()));
        publishEvent("INVENTORY_UPDATED", "orderId=" + orderId);

        audit.log(userId, "Order PAID: " + orderId);
        System.out.println("  OK: Order placed successfully! Order ID: " + orderId);
        if (flagged) System.out.println("  NOTICE: This order has been flagged for fraud review.");
        return orderId;
    }

    // ------------------------------------------------------------------ //
    // Task 11: Order Management                                            //
    // ------------------------------------------------------------------ //
    public void viewAllOrders() {
        if (orders.isEmpty()) { System.out.println("  (No orders yet)"); return; }
        System.out.println("\n  " + "-".repeat(80));
        orders.values().forEach(o -> System.out.println("  " + o));
        System.out.println("  " + "-".repeat(80));
    }

    public void searchOrder(String orderId) {
        Order o = orders.get(orderId);
        if (o == null) { System.out.println("  ERROR: Order '" + orderId + "' not found."); return; }
        printOrderDetail(o);
    }

    public void filterOrders(String userId, OrderStatus status) {
        List<Order> result = orders.values().stream()
                .filter(o -> (userId == null || o.getUserId().equals(userId))
                          && (status == null  || o.getStatus() == status))
                .collect(Collectors.toList());
        if (result.isEmpty()) { System.out.println("  (No matching orders)"); return; }
        result.forEach(o -> System.out.println("  " + o));
    }

    // ------------------------------------------------------------------ //
    // Task 12: Order Cancellation Engine                                   //
    // ------------------------------------------------------------------ //
    public boolean cancelOrder(String orderId) {
        Order order = orders.get(orderId);
        if (order == null) { System.out.println("  ERROR: Order not found."); return false; }

        ReentrantLock lock = orderLocks.get(orderId);
        lock.lock();
        try {
            if (order.getStatus() == OrderStatus.CANCELLED) {
                System.out.println("  ERROR: Order is already cancelled.");
                return false;
            }
            if (!order.transitionTo(OrderStatus.CANCELLED)) {
                System.out.println("  ERROR: Cannot cancel order in state: " + order.getStatus());
                return false;
            }
            // Restore stock
            for (OrderItem oi : order.getItems()) {
                int alreadyReturned = order.getReturnedItems().getOrDefault(oi.getProductId(), 0);
                int toRestore = oi.getQuantity() - alreadyReturned;
                if (toRestore > 0) productSvc.restoreStock(oi.getProductId(), toRestore);
            }
        } finally { lock.unlock(); }

        audit.log("OrderService", "Order CANCELLED: " + orderId);
        publishEvent("ORDER_CANCELLED", "orderId=" + orderId);
        System.out.println("  OK: Order " + orderId + " cancelled and stock restored.");
        return true;
    }

    // ------------------------------------------------------------------ //
    // Task 13: Return & Refund System                                      //
    // ------------------------------------------------------------------ //
    public boolean returnItem(String orderId, String productId, int qty) {
        Order order = orders.get(orderId);
        if (order == null) { System.out.println("  ERROR: Order not found."); return false; }
        if (order.getStatus() != OrderStatus.DELIVERED && order.getStatus() != OrderStatus.PAID) {
            System.out.println("  ERROR: Can only return items from DELIVERED or PAID orders.");
            return false;
        }

        ReentrantLock lock = orderLocks.get(orderId);
        lock.lock();
        try {
            // Find the item in order
            OrderItem target = null;
            for (OrderItem oi : order.getItems())
                if (oi.getProductId().equals(productId)) { target = oi; break; }

            if (target == null) { System.out.println("  ERROR: Product not in order."); return false; }

            int alreadyReturned = order.getReturnedItems().getOrDefault(productId, 0);
            int returnable = target.getQuantity() - alreadyReturned;
            if (qty > returnable) {
                System.out.println("  ERROR: Can return at most " + returnable + " unit(s).");
                return false;
            }

            order.getReturnedItems().merge(productId, qty, Integer::sum);
            productSvc.restoreStock(productId, qty);

            // Update order total
            double refund = qty * target.getUnitPrice();
            order.setTotal(Math.max(0, order.getTotal() - refund));
        } finally { lock.unlock(); }

        audit.log("OrderService", "Return: " + orderId + " product=" + productId + " qty=" + qty);
        System.out.println("  OK: Return processed. Stock restored.");
        return true;
    }

    // ------------------------------------------------------------------ //
    // Task 8: Advance order state (State Machine)                          //
    // ------------------------------------------------------------------ //
    public boolean advanceStatus(String orderId, OrderStatus newStatus) {
        Order order = orders.get(orderId);
        if (order == null) { System.out.println("  ERROR: Order not found."); return false; }
        ReentrantLock lock = orderLocks.get(orderId);
        lock.lock();
        try {
            if (!order.transitionTo(newStatus)) {
                System.out.println("  ERROR: Invalid transition " + order.getStatus() + " -> " + newStatus);
                return false;
            }
        } finally { lock.unlock(); }
        audit.log("OrderService", "Order " + orderId + " -> " + newStatus);
        System.out.println("  OK: Order " + orderId + " status -> " + newStatus);
        return true;
    }

    // ------------------------------------------------------------------ //
    // Task 14: Event-Driven System                                         //
    // ------------------------------------------------------------------ //
    private void publishEvent(String type, String payload) {
        String entry = "[" + LocalDateTime.now().format(FMT) + "] EVENT:" + type + " | " + payload;
        eventQueue.add(entry);
        audit.log("EventBus", "Published: " + type + " | " + payload);
    }

    public void showEvents() {
        if (eventQueue.isEmpty()) { System.out.println("  (No events yet)"); return; }
        eventQueue.forEach(e -> System.out.println("  " + e));
    }

    // ------------------------------------------------------------------ //
    // Task 17: Fraud Detection                                             //
    // ------------------------------------------------------------------ //
    private boolean checkFraud(String userId, double total) {
        long now = System.currentTimeMillis();
        List<Long> times = orderTimes.computeIfAbsent(userId, k -> Collections.synchronizedList(new ArrayList<>()));
        times.removeIf(t -> now - t > 60_000);

        boolean flagged = false;
        if (times.size() >= 3) {
            audit.log("FraudDetector", "ALERT: User " + userId + " placed " + (times.size()+1) + " orders in 1 min");
            System.out.println("  FRAUD ALERT: User '" + userId + "' is placing too many orders!");
            flagged = true;
        }
        if (total >= 50000) {
            audit.log("FraudDetector", "ALERT: High-value order Rs." + String.format("%.2f", total) + " by " + userId);
            System.out.println("  FRAUD ALERT: High-value order Rs." + String.format("%.2f", total) + " flagged.");
            flagged = true;
        }
        times.add(now);
        return flagged;
    }

    // ------------------------------------------------------------------ //
    // Task 4: Concurrency Simulation                                       //
    // ------------------------------------------------------------------ //
    public void simulateConcurrentUsers(String productId, int numUsers, int qtyEach) {
        System.out.println("\n  Simulating " + numUsers + " concurrent users trying to add " + qtyEach + " units each...");
        List<Thread> threads = new ArrayList<>();
        List<String> results = Collections.synchronizedList(new ArrayList<>());

        for (int i = 1; i <= numUsers; i++) {
            final String uid = "SIM_USER_" + i;
            threads.add(new Thread(() -> {
                boolean ok = cartSvc.addItem(uid, productId, qtyEach);
                results.add(uid + ": " + (ok ? "SUCCESS" : "FAILED"));
            }));
        }
        threads.forEach(Thread::start);
        threads.forEach(t -> { try { t.join(); } catch (InterruptedException ignored) {} });

        System.out.println("\n  Simulation Results:");
        results.forEach(r -> System.out.println("    " + r));
        audit.log("ConcurrencyTest", "Simulation done for " + productId);
    }

    // ------------------------------------------------------------------ //
    // Helpers                                                              //
    // ------------------------------------------------------------------ //
    private String buildCartHash(Cart cart) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, CartItem> e : cart.getItems().entrySet())
            sb.append(e.getKey()).append(":").append(e.getValue().getQuantity()).append(";");
        return String.valueOf(sb.toString().hashCode());
    }

    private void printOrderDetail(Order o) {
        System.out.println("\n  " + "-".repeat(60));
        System.out.println("  Order ID  : " + o.getOrderId());
        System.out.println("  User      : " + o.getUserId());
        System.out.println("  Status    : " + o.getStatus());
        System.out.println("  Created   : " + o.getCreatedAt().format(FMT));
        if (o.getCouponCode() != null) System.out.println("  Coupon    : " + o.getCouponCode());
        System.out.println("  Items:");
        for (OrderItem oi : o.getItems()) {
            int ret = o.getReturnedItems().getOrDefault(oi.getProductId(), 0);
            System.out.printf("    %-22s qty=%-3d  Rs.%.2f%s%n",
                    oi.getProductName(), oi.getQuantity(), oi.getSubtotal(),
                    ret > 0 ? "  (returned: " + ret + ")" : "");
        }
        System.out.printf("  Subtotal  : Rs.%.2f%n", o.getSubtotal());
        if (o.getDiscountAmount() > 0) System.out.printf("  Discount  : -Rs.%.2f%n", o.getDiscountAmount());
        System.out.printf("  Total     : Rs.%.2f%n", o.getTotal());
        System.out.println("  " + "-".repeat(60));
    }

    public Map<String, Order> getOrders() { return orders; }
}
