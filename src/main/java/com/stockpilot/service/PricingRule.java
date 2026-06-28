package com.stockpilot.service;

import com.stockpilot.model.Order;
import java.math.BigDecimal;

@FunctionalInterface
public interface PricingRule {
    /**
     * Calculates the discount amount for a given order.
     */
    BigDecimal applyRule(Order order);
}
