package com.stockpilot.service;

import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class ReportService {
    private final OrderService orderService;
    private final ProductService productService;

    public ReportService(OrderService orderService, ProductService productService) {
        this.orderService = orderService;
        this.productService = productService;
    }

    /**
     * Calculates total revenue in a period using Streams and BigDecimal reduce.
     */
    public BigDecimal getTotalRevenue(LocalDateTime start, LocalDateTime end) {
        return orderService.getAllOrders().stream()
                .filter(o -> !o.getOrderDate().isBefore(start) && !o.getOrderDate().isAfter(end))
                .filter(o -> "COMPLETED".equals(o.getStatus()))
                .map(Order::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Counts completed orders in a period.
     */
    public long getOrderCount(LocalDateTime start, LocalDateTime end) {
        return orderService.getAllOrders().stream()
                .filter(o -> !o.getOrderDate().isBefore(start) && !o.getOrderDate().isAfter(end))
                .filter(o -> "COMPLETED".equals(o.getStatus()))
                .count();
    }

    /**
     * Identifies top N best-selling product SKUs by total quantity sold.
     */
    public List<Map.Entry<String, Integer>> getTopNBestSellingProducts(int n) {
        return orderService.getAllOrders().stream()
                .filter(o -> "COMPLETED".equals(o.getStatus()))
                .flatMap(o -> o.getItems().stream())
                .collect(Collectors.groupingBy(
                        OrderItem::getSku,
                        Collectors.summingInt(OrderItem::getQuantity)
                ))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(n)
                .collect(Collectors.toList());
    }

    /**
     * Calculates total revenue grouped by product category.
     */
    public Map<String, BigDecimal> getRevenueByCategory() {
        return orderService.getAllOrders().stream()
                .filter(o -> "COMPLETED".equals(o.getStatus()))
                .flatMap(o -> o.getItems().stream())
                .collect(Collectors.groupingBy(
                        item -> {
                            try {
                                return productService.getProductBySku(item.getSku()).getCategory();
                            } catch (Exception e) {
                                return "Unknown Category";
                            }
                        },
                        Collectors.mapping(
                                OrderItem::getSubTotal,
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add)
                        )
                ));
    }

    /**
     * Finds products with stock levels below a threshold.
     */
    public List<Product> getLowStockProducts(int threshold) {
        return productService.getAllProducts().stream()
                .filter(p -> p.getStockQuantity() < threshold)
                .collect(Collectors.toList());
    }
}
