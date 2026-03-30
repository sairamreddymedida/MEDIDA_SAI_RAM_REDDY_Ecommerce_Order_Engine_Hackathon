package com.ecommerce.services;

import com.ecommerce.models.*;

import java.util.*;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Task 2:  Multi-User Cart System
 * Task 9:  Discount & Coupon Engine
 */
public class CartService {

    private static final Map<String, Object> COUPONS = new HashMap<>();
    static {
        COUPONS.put("SAVE10",  new double[]{10.0, 0});   // percent
        COUPONS.put("FLAT200", new double[]{200.0, 1});  // flat
    }

    private final Map<String, Cart>         carts      = new HashMap<>();
    private final Map<String, ReentrantLock> cartLocks = new HashMap<>();
    private final ReentrantLock globalLock = new ReentrantLock();
    private final ProductService productSvc;
    private final AuditService   audit;

    public CartService(ProductService productSvc, AuditService audit) {
        this.productSvc = productSvc;
        this.audit      = audit;
    }

    private Cart getOrCreate(String userId) {
        globalLock.lock();
        try {
            carts.computeIfAbsent(userId, Cart::new);
            cartLocks.computeIfAbsent(userId, k -> new ReentrantLock());
            return carts.get(userId);
        } finally {
            globalLock.unlock();
        }
    }

    private ReentrantLock getCartLock(String userId) {
        globalLock.lock();
        try {
            return cartLocks.computeIfAbsent(userId, k -> new ReentrantLock());
        } finally {
            globalLock.unlock();
        }
    }

    // ------------------------------------------------------------------ //
    // Add item                                                             //
    // ------------------------------------------------------------------ //
    public boolean addItem(String userId, String productId, int qty) {
        Product product = productSvc.getProduct(productId);
        if (product == null) { System.out.println("  ERROR: Product '" + productId + "' not found."); return false; }
        if (qty <= 0)        { System.out.println("  ERROR: Quantity must be positive."); return false; }

        if (!productSvc.reserveStock(productId, qty)) {
            System.out.println("  ERROR: Insufficient stock. Available: "
                    + product.getAvailableStock() + ", Requested: " + qty);
            return false;
        }

        Cart cart = getOrCreate(userId);
        ReentrantLock lock = getCartLock(userId);
        lock.lock();
        try {
            if (cart.getItems().containsKey(productId)) {
                cart.getItems().get(productId).setQuantity(cart.getItems().get(productId).getQuantity() + qty);
            } else {
                cart.getItems().put(productId, new CartItem(productId, product.getName(), qty, product.getPrice()));
            }
        } finally {
            lock.unlock();
        }
        audit.log(userId, "Added to cart: " + productId + " qty=" + qty);
        System.out.println("  OK: Added " + qty + "x '" + product.getName() + "' to cart.");
        return true;
    }

    // ------------------------------------------------------------------ //
    // Remove item                                                          //
    // ------------------------------------------------------------------ //
    public boolean removeItem(String userId, String productId) {
        Cart cart = getOrCreate(userId);
        ReentrantLock lock = getCartLock(userId);
        int qty;
        lock.lock();
        try {
            if (!cart.getItems().containsKey(productId)) {
                System.out.println("  ERROR: Product '" + productId + "' not in cart.");
                return false;
            }
            qty = cart.getItems().get(productId).getQuantity();
            cart.getItems().remove(productId);
        } finally {
            lock.unlock();
        }
        productSvc.releaseStock(productId, qty);
        audit.log(userId, "Removed from cart: " + productId + " qty=" + qty);
        System.out.println("  OK: Removed '" + productId + "' from cart.");
        return true;
    }

    // ------------------------------------------------------------------ //
    // View cart                                                            //
    // ------------------------------------------------------------------ //
    public void viewCart(String userId) {
        Cart cart = getOrCreate(userId);
        if (cart.isEmpty()) { System.out.println("  Cart for '" + userId + "' is empty."); return; }

        System.out.println("\n  Cart for user: " + userId);
        System.out.printf("  %-22s %5s %12s %12s%n", "Product", "Qty", "Unit Price", "Subtotal");
        System.out.println("  " + "-".repeat(55));
        for (CartItem item : cart.getItems().values()) {
            System.out.printf("  %-22s %5d  Rs.%8.2f  Rs.%8.2f%n",
                    item.getProductName(), item.getQuantity(), item.getUnitPrice(), item.getSubtotal());
        }
        System.out.println("  " + "-".repeat(55));
        System.out.printf("  %-40s Rs.%8.2f%n", "Subtotal:", cart.getSubtotal());
        if (cart.getDiscountAmount() > 0)
            System.out.printf("  %-40s -Rs.%7.2f%n",
                    "Discount (" + (cart.getCouponCode() != null ? cart.getCouponCode() : "auto") + "):",
                    cart.getDiscountAmount());
        System.out.printf("  %-40s Rs.%8.2f%n", "TOTAL:", cart.getTotal());
    }

    public Cart getCart(String userId)  { return getOrCreate(userId); }

    public void clearCart(String userId) {
        Cart cart = getOrCreate(userId);
        ReentrantLock lock = getCartLock(userId);
        lock.lock();
        try { cart.clear(); }
        finally { lock.unlock(); }
    }

    // ------------------------------------------------------------------ //
    // Task 9: Coupon Engine                                                //
    // ------------------------------------------------------------------ //
    public boolean applyCoupon(String userId, String code) {
        Cart cart = getOrCreate(userId);
        if (cart.isEmpty()) { System.out.println("  ERROR: Cart is empty. Add items first."); return false; }

        code = code.toUpperCase().trim();
        if (!COUPONS.containsKey(code)) { System.out.println("  ERROR: Invalid coupon '" + code + "'."); return false; }

        double subtotal = cart.getSubtotal();
        double autoDiscount = calcAutoDiscount(cart);

        double[] couponData = (double[]) COUPONS.get(code);
        double couponDiscount = couponData[1] == 0
                ? subtotal * couponData[0] / 100.0   // percent
                : couponData[0];                       // flat

        double total = Math.min(subtotal, autoDiscount + couponDiscount);

        ReentrantLock lock = getCartLock(userId);
        lock.lock();
        try {
            cart.setCouponCode(code);
            cart.setDiscountAmount(total);
        } finally { lock.unlock(); }

        audit.log(userId, "Coupon applied: " + code + " discount=Rs." + String.format("%.2f", total));
        System.out.printf("  OK: Coupon '%s' applied! Discount: Rs.%.2f%n", code, total);
        return true;
    }

    private double calcAutoDiscount(Cart cart) {
        double discount = 0;
        double subtotal = cart.getSubtotal();
        if (subtotal > 1000) discount += subtotal * 0.10;
        for (CartItem item : cart.getItems().values())
            if (item.getQuantity() > 3) discount += item.getSubtotal() * 0.05;
        return discount;
    }
}
