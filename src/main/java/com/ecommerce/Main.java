package com.ecommerce;

import com.ecommerce.services.*;
import com.ecommerce.cli.CLIMenu;

public class Main {
    public static void main(String[] args) {
        System.out.println("\n============================================================");
        System.out.println("    Distributed E-Commerce Order Engine");
        System.out.println("============================================================");
        System.out.println("    Simulating real-world backend behaviors...");
        System.out.println("============================================================\n");

        // Initialize services
        AuditService auditService         = new AuditService();
        ProductService productService     = new ProductService(auditService);
        CartService cartService           = new CartService(productService, auditService);
        PaymentService paymentService     = new PaymentService(auditService);
        OrderService orderService         = new OrderService(productService, cartService, paymentService, auditService);

        // Seed sample data
        seedData(productService, auditService);

        // Start CLI
        CLIMenu menu = new CLIMenu(productService, cartService, orderService, paymentService, auditService);
        menu.run();
    }

    private static void seedData(ProductService productService, AuditService audit) {
        productService.addProduct("P001", "iPhone 15",       49999.0, 10, true);
        productService.addProduct("P002", "Samsung Galaxy",  35999.0,  5, true);
        productService.addProduct("P003", "Laptop Dell",     65000.0,  3, true);
        productService.addProduct("P004", "Wireless Mouse",    799.0, 50, true);
        productService.addProduct("P005", "Mechanical KB",    2499.0,  2, true);
        audit.log("SYSTEM", "Sample products seeded successfully");
    }
}
