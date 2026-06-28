package com.stockpilot.service;

import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class BulkDiscount extends DiscountPolicy {
    private final int minQuantity;
    private final BigDecimal discountPercentage; // e.g. 0.10 for 10%

    public BulkDiscount(int minQuantity, BigDecimal discountPercentage) {
        if (minQuantity <= 0) {
            throw new IllegalArgumentException("Minimum quantity must be positive.");
        }
        if (discountPercentage == null || discountPercentage.compareTo(BigDecimal.ZERO) < 0 || discountPercentage.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("Discount percentage must be between 0 and 1.");
        }
        this.minQuantity = minQuantity;
        this.discountPercentage = discountPercentage;
    }

    @Override
    public BigDecimal calculateDiscount(Order order) {
        int totalQuantity = order.getItems().stream()
                .mapToInt(OrderItem::getQuantity)
                .sum();

        if (totalQuantity >= minQuantity) {
            return order.getRawTotal().multiply(discountPercentage).setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.ZERO;
    }

    @Override
    public String getPolicyName() {
        return String.format("Bulk Discount (%.0f%% off for >= %d items)", 
                discountPercentage.multiply(BigDecimal.valueOf(100)), minQuantity);
    }
}
