package com.example.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Represents a customer order.
 */
public class Order {

    private final String customerId;
    private final List<Product> products;
    private final double total;
    private final LocalDateTime createdAt;

    public Order(String customerId, List<Product> products, double total) {
        this.customerId = customerId;
        this.products = products;
        this.total = total;
        this.createdAt = LocalDateTime.now();
    }

    public String getCustomerId() { return customerId; }
    public List<Product> getProducts() { return products; }
    public double getTotal() { return total; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    @Override
    public String toString() {
        return "Order{customer=" + customerId + ", total=" + total + ", items=" + products.size() + "}";
    }
}
