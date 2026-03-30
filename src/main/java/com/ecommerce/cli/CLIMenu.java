package com.ecommerce.cli;

import com.ecommerce.models.OrderStatus;
import com.ecommerce.services.*;

import java.util.Scanner;

/**
 * CLI Menu — All 14 menu options from the hackathon spec.
 */
public class CLIMenu {

    private final ProductService productSvc;
    private final CartService    cartSvc;
    private final OrderService   orderSvc;
    private final PaymentService paymentSvc;
    private final AuditService   auditSvc;
    private final Scanner        sc = new Scanner(System.in);

    private String currentUser = "USER_1";  // default active user

    public CLIMenu(ProductService productSvc, CartService cartSvc,
                   OrderService orderSvc, PaymentService paymentSvc,
                   AuditService auditSvc) {
        this.productSvc = productSvc;
        this.cartSvc    = cartSvc;
        this.orderSvc   = orderSvc;
        this.paymentSvc = paymentSvc;
        this.auditSvc   = auditSvc;
    }

    public void run() {
        while (true) {
            printMenu();
            String choice = sc.nextLine().trim();
            System.out.println();
            switch (choice) {
                case "1"  -> addProduct();
                case "2"  -> productSvc.viewProducts();
                case "3"  -> addToCart();
                case "4"  -> removeFromCart();
                case "5"  -> cartSvc.viewCart(currentUser);
                case "6"  -> applyCoupon();
                case "7"  -> placeOrder();
                case "8"  -> cancelOrder();
                case "9"  -> viewOrders();
                case "10" -> productSvc.showLowStockAlert();
                case "11" -> returnProduct();
                case "12" -> simulateConcurrent();
                case "13" -> viewLogs();
                case "14" -> toggleFailureMode();
                case "15" -> switchUser();
                case "16" -> advanceOrderStatus();
                case "17" -> orderSvc.showEvents();
                case "0"  -> { System.out.println("  Goodbye!"); return; }
                default   -> System.out.println("  Invalid option. Try again.");
            }
            System.out.println();
        }
    }

    // ------------------------------------------------------------------ //
    private void printMenu() {
        System.out.println("============================================================");
        System.out.println("  Active User: " + currentUser
                + (paymentSvc.isFailureMode() ? "  [FAILURE MODE ON]" : ""));
        System.out.println("============================================================");
        System.out.println("  1.  Add Product");
        System.out.println("  2.  View Products");
        System.out.println("  3.  Add to Cart");
        System.out.println("  4.  Remove from Cart");
        System.out.println("  5.  View Cart");
        System.out.println("  6.  Apply Coupon");
        System.out.println("  7.  Place Order");
        System.out.println("  8.  Cancel Order");
        System.out.println("  9.  View Orders");
        System.out.println("  10. Low Stock Alert");
        System.out.println("  11. Return Product");
        System.out.println("  12. Simulate Concurrent Users");
        System.out.println("  13. View Logs");
        System.out.println("  14. Toggle Failure Mode");
        System.out.println("  15. Switch User");
        System.out.println("  16. Advance Order Status");
        System.out.println("  17. View Event Queue");
        System.out.println("  0.  Exit");
        System.out.println("============================================================");
        System.out.print("  Choice: ");
    }

    // ------------------------------------------------------------------ //
    private void addProduct() {
        System.out.print("  Product ID   : "); String id    = sc.nextLine().trim();
        System.out.print("  Product Name : "); String name  = sc.nextLine().trim();
        System.out.print("  Price (Rs.)  : "); double price = parseDouble(sc.nextLine());
        System.out.print("  Stock Qty    : "); int    stock = parseInt(sc.nextLine());
        productSvc.addProduct(id, name, price, stock, false);
    }

    private void addToCart() {
        productSvc.viewProducts();
        System.out.print("  Product ID : "); String id  = sc.nextLine().trim();
        System.out.print("  Quantity   : "); int    qty = parseInt(sc.nextLine());
        cartSvc.addItem(currentUser, id, qty);
    }

    private void removeFromCart() {
        cartSvc.viewCart(currentUser);
        System.out.print("  Product ID to remove: "); String id = sc.nextLine().trim();
        cartSvc.removeItem(currentUser, id);
    }

    private void applyCoupon() {
        System.out.println("  Available coupons: SAVE10 (10% off)  |  FLAT200 (Rs.200 off)");
        System.out.print("  Enter coupon code: "); String code = sc.nextLine().trim();
        cartSvc.applyCoupon(currentUser, code);
    }

    private void placeOrder() {
        cartSvc.viewCart(currentUser);
        System.out.print("  Confirm order? (yes/no): ");
        if (sc.nextLine().trim().equalsIgnoreCase("yes")) {
            orderSvc.placeOrder(currentUser);
        } else {
            System.out.println("  Order cancelled by user.");
        }
    }

    private void cancelOrder() {
        viewOrders();
        System.out.print("  Enter Order ID to cancel: "); String id = sc.nextLine().trim();
        orderSvc.cancelOrder(id);
    }

    private void viewOrders() {
        System.out.println("\n  View options: 1=All  2=By User  3=By Status  4=Search by ID");
        System.out.print("  Choice: ");
        String c = sc.nextLine().trim();
        switch (c) {
            case "1" -> orderSvc.viewAllOrders();
            case "2" -> { System.out.print("  User ID: "); orderSvc.filterOrders(sc.nextLine().trim(), null); }
            case "3" -> {
                System.out.println("  Statuses: CREATED PENDING_PAYMENT PAID SHIPPED DELIVERED FAILED CANCELLED");
                System.out.print("  Status: ");
                try { orderSvc.filterOrders(null, OrderStatus.valueOf(sc.nextLine().trim().toUpperCase())); }
                catch (Exception e) { System.out.println("  Invalid status."); }
            }
            case "4" -> { System.out.print("  Order ID: "); orderSvc.searchOrder(sc.nextLine().trim()); }
            default  -> orderSvc.viewAllOrders();
        }
    }

    private void returnProduct() {
        System.out.print("  Order ID   : "); String orderId   = sc.nextLine().trim();
        System.out.print("  Product ID : "); String productId = sc.nextLine().trim();
        System.out.print("  Quantity   : "); int    qty       = parseInt(sc.nextLine());
        orderSvc.returnItem(orderId, productId, qty);
    }

    private void simulateConcurrent() {
        productSvc.viewProducts();
        System.out.print("  Product ID      : "); String pid      = sc.nextLine().trim();
        System.out.print("  Number of users : "); int    users    = parseInt(sc.nextLine());
        System.out.print("  Qty each user   : "); int    qtyEach  = parseInt(sc.nextLine());
        orderSvc.simulateConcurrentUsers(pid, users, qtyEach);
    }

    private void viewLogs() {
        System.out.println("\n  ===== AUDIT LOGS =====");
        auditSvc.printLogs();
    }

    private void toggleFailureMode() {
        boolean current = paymentSvc.isFailureMode();
        System.out.println("  Failure mode currently: " + (current ? "ON" : "OFF"));
        System.out.print("  Toggle? (yes/no): ");
        if (sc.nextLine().trim().equalsIgnoreCase("yes")) {
            paymentSvc.setFailureMode(!current);
        }
    }

    private void switchUser() {
        System.out.print("  Enter user ID (e.g. USER_1, USER_2): ");
        String uid = sc.nextLine().trim();
        if (!uid.isEmpty()) { currentUser = uid; System.out.println("  Switched to user: " + currentUser); }
    }

    private void advanceOrderStatus() {
        System.out.print("  Order ID  : "); String orderId = sc.nextLine().trim();
        System.out.println("  New Status: PENDING_PAYMENT | PAID | SHIPPED | DELIVERED | FAILED | CANCELLED");
        System.out.print("  Status    : ");
        try {
            OrderStatus ns = OrderStatus.valueOf(sc.nextLine().trim().toUpperCase());
            orderSvc.advanceStatus(orderId, ns);
        } catch (Exception e) { System.out.println("  Invalid status."); }
    }

    // ------------------------------------------------------------------ //
    private double parseDouble(String s) {
        try { return Double.parseDouble(s.trim()); }
        catch (NumberFormatException e) { System.out.println("  Invalid number, using 0."); return 0; }
    }

    private int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); }
        catch (NumberFormatException e) { System.out.println("  Invalid number, using 0."); return 0; }
    }
}
