package com.ecommerce.models;

import java.util.*;

public class Cart {
    private final String userId;
    private final Map<String, CartItem> items = new LinkedHashMap<>();
    private String couponCode    = null;
    private double discountAmount = 0.0;

    public Cart(String userId) { this.userId = userId; }

    public String              getUserId()        { return userId; }
    public Map<String, CartItem> getItems()       { return items; }
    public String              getCouponCode()    { return couponCode; }
    public double              getDiscountAmount(){ return discountAmount; }

    public void setCouponCode(String code)         { this.couponCode = code; }
    public void setDiscountAmount(double amount)   { this.discountAmount = amount; }

    public double getSubtotal() {
        return items.values().stream().mapToDouble(CartItem::getSubtotal).sum();
    }

    public double getTotal() {
        return Math.max(0.0, getSubtotal() - discountAmount);
    }

    public boolean isEmpty() { return items.isEmpty(); }

    public void clear() {
        items.clear();
        couponCode     = null;
        discountAmount = 0.0;
    }
}
