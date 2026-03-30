package com.ecommerce.models;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Order {
    private final String         orderId;
    private final String         userId;
    private final List<OrderItem> items;
    private final double         subtotal;
    private final double         discountAmount;
    private double               total;
    private OrderStatus          status;
    private final LocalDateTime  createdAt;
    private LocalDateTime        updatedAt;
    private final String         couponCode;
    private final Map<String, Integer> returnedItems = new HashMap<>();

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public Order(String orderId, String userId, List<OrderItem> items,
                 double subtotal, double discountAmount, double total,
                 OrderStatus status, String couponCode) {
        this.orderId        = orderId;
        this.userId         = userId;
        this.items          = new ArrayList<>(items);
        this.subtotal       = subtotal;
        this.discountAmount = discountAmount;
        this.total          = total;
        this.status         = status;
        this.couponCode     = couponCode;
        this.createdAt      = LocalDateTime.now();
        this.updatedAt      = LocalDateTime.now();
    }

    public boolean transitionTo(OrderStatus newStatus) {
        if (status.canTransitionTo(newStatus)) {
            this.status    = newStatus;
            this.updatedAt = LocalDateTime.now();
            return true;
        }
        return false;
    }

    public String         getOrderId()        { return orderId; }
    public String         getUserId()         { return userId; }
    public List<OrderItem> getItems()         { return items; }
    public double         getSubtotal()       { return subtotal; }
    public double         getDiscountAmount() { return discountAmount; }
    public double         getTotal()          { return total; }
    public OrderStatus    getStatus()         { return status; }
    public LocalDateTime  getCreatedAt()      { return createdAt; }
    public String         getCouponCode()     { return couponCode; }
    public Map<String, Integer> getReturnedItems() { return returnedItems; }

    public void setTotal(double total) { this.total = total; }

    @Override
    public String toString() {
        return String.format("Order#%s | User:%-8s | Rs.%-9.2f | Status:%-15s | %s",
                orderId, userId, total, status.name(), createdAt.format(FMT));
    }
}
