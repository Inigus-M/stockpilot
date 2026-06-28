package com.stockpilot.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Order {
    private Integer id;
    private Integer customerId;
    private LocalDateTime orderDate;
    private BigDecimal totalPrice;
    private BigDecimal discountAmount;
    private String discountApplied;
    private String status;
    private List<OrderItem> items = new ArrayList<>();

    public Order() {}

    public Order(Integer id, Integer customerId, LocalDateTime orderDate, BigDecimal totalPrice, BigDecimal discountAmount, String discountApplied, String status) {
        this.id = id;
        this.customerId = customerId;
        this.orderDate = orderDate;
        this.totalPrice = totalPrice;
        this.discountAmount = discountAmount;
        this.discountApplied = discountApplied;
        this.status = status;
    }

    public Order(Integer customerId, LocalDateTime orderDate, BigDecimal totalPrice, BigDecimal discountAmount, String discountApplied, String status) {
        this(null, customerId, orderDate, totalPrice, discountAmount, discountApplied, status);
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Integer customerId) {
        this.customerId = customerId;
    }

    public LocalDateTime getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDateTime orderDate) {
        this.orderDate = orderDate;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(BigDecimal totalPrice) {
        this.totalPrice = totalPrice;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }

    public String getDiscountApplied() {
        return discountApplied;
    }

    public void setDiscountApplied(String discountApplied) {
        this.discountApplied = discountApplied;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(List<OrderItem> items) {
        this.items = items;
    }

    public void addItem(OrderItem item) {
        if (item != null) {
            item.setOrderId(this.id);
            this.items.add(item);
        }
    }

    public BigDecimal getRawTotal() {
        return items.stream()
                .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Order order = (Order) o;
        return Objects.equals(id, order.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("Order[ID=%s, CustomerID=%s, Date=%s, RawTotal=$%s, Discount=$%s, NetTotal=$%s, Status=%s, ItemsCount=%d]",
                id, customerId, orderDate, getRawTotal(), discountAmount, totalPrice, status, items.size());
    }
}
