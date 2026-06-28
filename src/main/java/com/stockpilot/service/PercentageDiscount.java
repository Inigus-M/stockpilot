package com.stockpilot.service;

import com.stockpilot.model.Order;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class PercentageDiscount extends DiscountPolicy {
    private final BigDecimal percentage; // e.g. 0.10 for 10%

    public PercentageDiscount(BigDecimal percentage) {
        if (percentage == null || percentage.compareTo(BigDecimal.ZERO) < 0 || percentage.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("Percentage must be between 0 and 1.");
        }
        this.percentage = percentage;
    }

    @Override
    public BigDecimal calculateDiscount(Order order) {
        BigDecimal rawTotal = order.getRawTotal();
        return rawTotal.multiply(percentage).setScale(4, RoundingMode.HALF_UP);
    }

    @Override
    public String getPolicyName() {
        return String.format("Percentage Discount (%.0f%%)", percentage.multiply(BigDecimal.valueOf(100)));
    }
}
