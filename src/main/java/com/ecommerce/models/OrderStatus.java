package com.ecommerce.models;

import java.util.*;

public enum OrderStatus {
    CREATED,
    PENDING_PAYMENT,
    PAID,
    SHIPPED,
    DELIVERED,
    FAILED,
    CANCELLED;

    private static final Map<OrderStatus, List<OrderStatus>> TRANSITIONS = new HashMap<>();

    static {
        TRANSITIONS.put(CREATED,         Arrays.asList(PENDING_PAYMENT, CANCELLED));
        TRANSITIONS.put(PENDING_PAYMENT, Arrays.asList(PAID, FAILED, CANCELLED));
        TRANSITIONS.put(PAID,            Arrays.asList(SHIPPED, CANCELLED));
        TRANSITIONS.put(SHIPPED,         Arrays.asList(DELIVERED));
        TRANSITIONS.put(DELIVERED,       Collections.emptyList());
        TRANSITIONS.put(FAILED,          Collections.emptyList());
        TRANSITIONS.put(CANCELLED,       Collections.emptyList());
    }

    public boolean canTransitionTo(OrderStatus next) {
        List<OrderStatus> allowed = TRANSITIONS.getOrDefault(this, Collections.emptyList());
        return allowed.contains(next);
    }
}
