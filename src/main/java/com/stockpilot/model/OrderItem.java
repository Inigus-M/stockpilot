package com.stockpilot.model;

import java.math.BigDecimal;
import java.util.Objects;

public class OrderItem {
    private Integer id;
    private Integer orderId;
    private Integer productId;
    private String sku;
    private String name;
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal priceAfterDiscount;

    public OrderItem() {}

    public OrderItem(Integer id, Integer orderId, Integer productId, String sku, String name, int quantity, BigDecimal unitPrice, BigDecimal priceAfterDiscount) {
        this.id = id;
        this.orderId = orderId;
        this.productId = productId;
        this.sku = sku;
        this.name = name;
        setQuantity(quantity);
        setUnitPrice(unitPrice);
        setPriceAfterDiscount(priceAfterDiscount);
    }

    public OrderItem(Integer productId, String sku, String name, int quantity, BigDecimal unitPrice, BigDecimal priceAfterDiscount) {
        this(null, null, productId, sku, name, quantity, unitPrice, priceAfterDiscount);
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getOrderId() {
        return orderId;
    }

    public void setOrderId(Integer orderId) {
        this.orderId = orderId;
    }

    public Integer getProductId() {
        return productId;
    }

    public void setProductId(Integer productId) {
        this.productId = productId;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive.");
        }
        this.quantity = quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Unit price cannot be negative.");
        }
        this.unitPrice = unitPrice;
    }

    public BigDecimal getPriceAfterDiscount() {
        return priceAfterDiscount;
    }

    public void setPriceAfterDiscount(BigDecimal priceAfterDiscount) {
        if (priceAfterDiscount == null || priceAfterDiscount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Discounted price cannot be negative.");
        }
        this.priceAfterDiscount = priceAfterDiscount;
    }

    public BigDecimal getSubTotal() {
        return priceAfterDiscount.multiply(BigDecimal.valueOf(quantity));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderItem item = (OrderItem) o;
        return Objects.equals(id, item.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("OrderItem[ID=%s, SKU=%s, Name='%s', Qty=%d, Price=$%s, AfterDiscount=$%s, SubTotal=$%s]",
                id, sku, name, quantity, unitPrice, priceAfterDiscount, getSubTotal());
    }
}
