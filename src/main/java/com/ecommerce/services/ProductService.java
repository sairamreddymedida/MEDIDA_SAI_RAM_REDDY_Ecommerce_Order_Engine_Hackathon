package com.ecommerce.services;

import com.ecommerce.models.Product;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Task 1:  Product Management
 * Task 3:  Real-Time Stock Reservation
 * Task 4:  Concurrency Simulation (per-product locks)
 * Task 10: Inventory Alert System
 * Task 20: Microservice Simulation — Product Service
 */
public class ProductService {

    private static final int LOW_STOCK_THRESHOLD = 3;

    private final Map<String, Product>       products     = new LinkedHashMap<>();
    private final Map<String, ReentrantLock> productLocks = new ConcurrentHashMap<>();
    private final ReentrantLock              globalLock   = new ReentrantLock();
    private final AuditService               audit;

    public ProductService(AuditService audit) {
        this.audit = audit;
    }

    // ------------------------------------------------------------------ //
    // Task 1: Product Management                                           //
    // ------------------------------------------------------------------ //
    public boolean addProduct(String id, String name, double price, int stock, boolean silent) {
        globalLock.lock();
        try {
            if (products.containsKey(id)) {
                if (!silent) System.out.println("  ERROR: Product ID '" + id + "' already exists.");
                return false;
            }
            if (stock < 0) {
                if (!silent) System.out.println("  ERROR: Stock cannot be negative.");
                return false;
            }
            products.put(id, new Product(id, name, price, stock));
            productLocks.put(id, new ReentrantLock());
        } finally {
            globalLock.unlock();
        }
        audit.log("ProductService", "Product added: " + id + " '" + name + "' stock=" + stock);
        if (!silent) System.out.println("  OK: Product '" + name + "' added successfully.");
        return true;
    }

    public Product getProduct(String id) {
        return products.get(id);
    }

    public List<Product> getAllProducts() {
        return new ArrayList<>(products.values());
    }

    public void viewProducts() {
        List<Product> all = getAllProducts();
        if (all.isEmpty()) { System.out.println("  (No products available)"); return; }
        System.out.printf("%n  %-8s %-22s %10s %7s %10s  %s%n", "ID", "Name", "Price", "Stock", "Available", "Status");
        System.out.println("  " + "-".repeat(68));
        for (Product p : all) {
            String status = p.getAvailableStock() <= LOW_STOCK_THRESHOLD ? "LOW STOCK" : "OK";
            System.out.printf("  %-8s %-22s Rs.%8.2f %7d %10d  %s%n",
                    p.getProductId(), p.getName(), p.getPrice(),
                    p.getStock(), p.getAvailableStock(), status);
        }
    }

    // ------------------------------------------------------------------ //
    // Task 3: Real-Time Stock Reservation                                  //
    // ------------------------------------------------------------------ //
    public boolean reserveStock(String id, int qty) {
        ReentrantLock lock = productLocks.get(id);
        if (lock == null) return false;
        lock.lock();
        try {
            Product p = products.get(id);
            if (p == null || p.getAvailableStock() < qty) return false;
            p.setReserved(p.getReserved() + qty);
            audit.log("ProductService", "Stock reserved: " + id + " qty=" + qty);
            return true;
        } finally {
            lock.unlock();
        }
    }

    public void releaseStock(String id, int qty) {
        ReentrantLock lock = productLocks.get(id);
        if (lock == null) return;
        lock.lock();
        try {
            Product p = products.get(id);
            if (p != null) {
                p.setReserved(Math.max(0, p.getReserved() - qty));
                audit.log("ProductService", "Stock released: " + id + " qty=" + qty);
            }
        } finally {
            lock.unlock();
        }
    }

    public boolean deductStock(String id, int qty) {
        ReentrantLock lock = productLocks.get(id);
        if (lock == null) return false;
        lock.lock();
        try {
            Product p = products.get(id);
            if (p == null) return false;
            p.setReserved(Math.max(0, p.getReserved() - qty));
            p.setStock(p.getStock() - qty);
            audit.log("ProductService", "Stock deducted: " + id + " qty=" + qty + " remaining=" + p.getStock());
            return true;
        } finally {
            lock.unlock();
        }
    }

    public void restoreStock(String id, int qty) {
        ReentrantLock lock = productLocks.get(id);
        if (lock == null) return;
        lock.lock();
        try {
            Product p = products.get(id);
            if (p != null) {
                p.setStock(p.getStock() + qty);
                audit.log("ProductService", "Stock restored: " + id + " qty=" + qty);
            }
        } finally {
            lock.unlock();
        }
    }

    // ------------------------------------------------------------------ //
    // Task 10: Low Stock Alert                                             //
    // ------------------------------------------------------------------ //
    public void showLowStockAlert() {
        List<Product> low = new ArrayList<>();
        for (Product p : products.values())
            if (p.getAvailableStock() <= LOW_STOCK_THRESHOLD) low.add(p);

        if (low.isEmpty()) { System.out.println("  OK: All products have sufficient stock."); return; }
        System.out.println("\n  LOW STOCK ALERT (" + low.size() + " product(s)):");
        System.out.println("  " + "-".repeat(50));
        for (Product p : low) {
            String flag = p.getAvailableStock() == 0 ? "OUT OF STOCK" : "LOW";
            System.out.printf("  [%s]  %s '%s' - Available: %d%n",
                    flag, p.getProductId(), p.getName(), p.getAvailableStock());
        }
    }
}
