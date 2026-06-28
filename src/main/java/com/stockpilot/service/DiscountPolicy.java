package com.stockpilot.service;

import com.stockpilot.model.Order;
import java.math.BigDecimal;

public abstract class DiscountPolicy {
    public abstract BigDecimal calculateDiscount(Order order);
    public abstract String getPolicyName();
}
