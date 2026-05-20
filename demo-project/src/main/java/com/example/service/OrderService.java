package com.example.service;

import com.example.model.Order;
import com.example.model.Product;

import java.util.List;

/**
 * Handles order processing, pricing, and discount calculations.
 */
public class OrderService {

    private final DiscountService discountService;

    public OrderService() {
        this.discountService = new DiscountService();
    }

    public double calculateTotal(List<Product> products) {
        if (products == null || products.isEmpty()) {
            throw new IllegalArgumentException("Product list cannot be null or empty");
        }
        double total = 0;
        for (Product p : products) {
            total += p.getPrice() * p.getQuantity();
        }
        return total;
    }

    // ============================================================
    // DEMO: Uncomment the methods below to simulate a code change,
    //       then run: run-demo.bat
    // ============================================================

    // public double calculateTotalWithDiscount(List<Product> products, double discountPercent) {
    //     double total = calculateTotal(products);
    //     double discount = discountService.applyDiscount(total, discountPercent);
    //     return total - discount;
    // }

    // public Order createOrder(String customerId, List<Product> products) {
    //     if (customerId == null || customerId.isBlank()) {
    //         throw new IllegalArgumentException("Customer ID is required");
    //     }
    //     double total = calculateTotal(products);
    //     return new Order(customerId, products, total);
    // }

    // public String getOrderSummary(String customerId, List<Product> products) {
    //     Order order = createOrder(customerId, products);
    //     return "Order for " + customerId + " | Items: " + products.size() + " | Total: $" + order.getTotal();
    // }
}
