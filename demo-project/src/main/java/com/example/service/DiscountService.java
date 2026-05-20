package com.example.service;

/**
 * Handles discount calculations for orders.
 */
public class DiscountService {

    public double applyDiscount(double amount, double discountPercent) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount cannot be negative");
        }
        if (discountPercent < 0 || discountPercent > 100) {
            throw new IllegalArgumentException("Discount must be between 0 and 100");
        }
        return amount * (discountPercent / 100.0);
    }

    // ============================================================
    // DEMO: Uncomment the methods below to simulate a code change,
    //       then run: run-demo.bat
    // ============================================================

    // public double getBulkDiscount(int quantity) {
    //     if (quantity <= 0) return 0;
    //     if (quantity >= 100) return 20.0;
    //     if (quantity >= 50) return 15.0;
    //     if (quantity >= 20) return 10.0;
    //     if (quantity >= 10) return 5.0;
    //     return 0;
    // }

    // public boolean isEligibleForFreeShipping(double orderTotal) {
    //     return orderTotal >= 50.0;
    // }
}
