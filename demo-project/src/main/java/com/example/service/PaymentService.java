package com.example.service;

import com.example.model.Order;

/**
 * Processes payments for orders.
 * Depends on OrderService for total calculation.
 */
public class PaymentService {

    private final OrderService orderService;

    public PaymentService() {
        this.orderService = new OrderService();
    }

    public double processPayment(double amount, String currency) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency is required");
        }

        double fee = calculateProcessingFee(amount, currency);
        return amount + fee;
    }

    public double calculateProcessingFee(double amount, String currency) {
        double rate = switch (currency.toUpperCase()) {
            case "USD" -> 0.029;
            case "EUR" -> 0.025;
            case "GBP" -> 0.027;
            case "INR" -> 0.020;
            default -> 0.035;
        };
        return Math.round(amount * rate * 100.0) / 100.0;
    }

    // ============================================================
    // DEMO: Uncomment the method below to simulate a code change,
    //       then run: run-demo.bat
    // ============================================================

    // public String generateReceiptId(Order order) {
    //     if (order == null) {
    //         throw new NullPointerException("Order cannot be null");
    //     }
    //     return "RCP-" + order.getCustomerId() + "-" + System.currentTimeMillis();
    // }
}
