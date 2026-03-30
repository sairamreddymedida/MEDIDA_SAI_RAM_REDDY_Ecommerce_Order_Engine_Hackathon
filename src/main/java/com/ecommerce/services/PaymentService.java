package com.ecommerce.services;

import java.util.Random;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Task 6:  Payment Simulation
 * Task 18: Failure Injection System
 */
public class PaymentService {

    private final AuditService  audit;
    private final Random        random       = new Random();
    private final ReentrantLock lock         = new ReentrantLock();
    private boolean             failureMode  = false;

    public PaymentService(AuditService audit) { this.audit = audit; }

    // ------------------------------------------------------------------ //
    // Task 6: Payment Simulation (30% random failure)                     //
    // ------------------------------------------------------------------ //
    public boolean processPayment(String orderId, double amount) {
        lock.lock();
        boolean isFailing = failureMode;
        lock.unlock();

        if (isFailing) {
            audit.log("PaymentService", "Payment INJECTED FAILURE for order " + orderId);
            System.out.println("  [Failure Injection] Payment service force-failed.");
            return false;
        }
        if (random.nextDouble() < 0.30) {
            audit.log("PaymentService", "Payment FAILED (random) for order " + orderId + " Rs." + String.format("%.2f", amount));
            return false;
        }
        audit.log("PaymentService", "Payment SUCCESS for order " + orderId + " Rs." + String.format("%.2f", amount));
        return true;
    }

    // ------------------------------------------------------------------ //
    // Task 18: Failure Injection                                           //
    // ------------------------------------------------------------------ //
    public void setFailureMode(boolean enabled) {
        lock.lock();
        try { failureMode = enabled; }
        finally { lock.unlock(); }
        String state = enabled ? "ENABLED" : "DISABLED";
        audit.log("PaymentService", "Failure injection " + state);
        System.out.println("  Payment failure injection: " + state);
    }

    public boolean isFailureMode() {
        lock.lock();
        try { return failureMode; }
        finally { lock.unlock(); }
    }
}
