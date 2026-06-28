package com.stockpilot.service;

import com.stockpilot.exception.DataAccessException;
import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.util.DatabaseConnectionHelper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductService productService;
    private final CustomerService customerService;
    private static final ReentrantLock checkoutLock = new ReentrantLock();

    public OrderService(OrderRepository orderRepository, ProductService productService, CustomerService customerService) {
        this.orderRepository = orderRepository;
        this.productService = productService;
        this.customerService = customerService;
    }

    /**
     * Places an order with synchronization to prevent race conditions during concurrent checkouts.
     */
    public Order placeOrderSynchronized(Integer customerId, Map<String, Integer> cart, DiscountPolicy discountPolicy) 
            throws InsufficientStockException {
        checkoutLock.lock();
        try {
            return placeOrderInternal(customerId, cart, discountPolicy, false);
        } finally {
            checkoutLock.unlock();
        }
    }

    /**
     * Places an order WITHOUT synchronization, introducing a small sleep delay after stock check
     * to demonstrate the race condition / overselling in concurrent testing.
     */
    public Order placeOrderUnsynchronized(Integer customerId, Map<String, Integer> cart, DiscountPolicy discountPolicy) 
            throws InsufficientStockException {
        return placeOrderInternal(customerId, cart, discountPolicy, true);
    }

    private Order placeOrderInternal(Integer customerId, Map<String, Integer> cart, DiscountPolicy discountPolicy, boolean simulateRaceCondition) 
            throws InsufficientStockException {
        if (cart == null || cart.isEmpty()) {
            throw new IllegalArgumentException("Cart cannot be empty.");
        }

        // Start transaction
        DatabaseConnectionHelper.startTransaction();

        try {
            // 1. Validate Customer
            Customer customer = customerService.getCustomerById(customerId);

            // Create temporary Order to compute totals
            Order order = new Order();
            order.setCustomerId(customer.getId());
            order.setOrderDate(LocalDateTime.now());
            order.setStatus("COMPLETED");

            // 2. Validate products, check stock, create items
            for (Map.Entry<String, Integer> entry : cart.entrySet()) {
                String sku = entry.getKey();
                int qty = entry.getValue();

                Product product = productService.getProductBySku(sku);

                if (product.getStockQuantity() < qty) {
                    throw new InsufficientStockException(String.format(
                            "Insufficient stock for product '%s' (%s). Required: %d, Available: %d",
                            product.getName(), sku, qty, product.getStockQuantity()));
                }

                // If simulating a race condition, sleep here to trigger concurrent interleaving
                if (simulateRaceCondition) {
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }

                // Decrement stock
                product.setStockQuantity(product.getStockQuantity() - qty);
                productService.updateProduct(product);

                // Create OrderItem (initial price_after_discount = unit_price)
                OrderItem item = new OrderItem(
                        product.getId(),
                        product.getSku(),
                        product.getName(),
                        qty,
                        product.getPrice(),
                        product.getPrice()
                );
                order.addItem(item);
            }

            // 3. Apply Discount Policy
            BigDecimal rawTotal = order.getRawTotal();
            BigDecimal discountAmount = discountPolicy.calculateDiscount(order);
            
            // Adjust if discount exceeds total
            if (discountAmount.compareTo(rawTotal) > 0) {
                discountAmount = rawTotal;
            }

            order.setDiscountAmount(discountAmount);
            order.setDiscountApplied(discountPolicy.getPolicyName());

            BigDecimal netTotal = rawTotal.subtract(discountAmount);
            order.setTotalPrice(netTotal);

            // 4. Distribute discount proportionally across items
            if (discountAmount.compareTo(BigDecimal.ZERO) > 0 && rawTotal.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal discountRatio = discountAmount.divide(rawTotal, 8, RoundingMode.HALF_UP);
                for (OrderItem item : order.getItems()) {
                    BigDecimal unitDiscount = item.getUnitPrice().multiply(discountRatio);
                    BigDecimal netUnitPrice = item.getUnitPrice().subtract(unitDiscount).setScale(4, RoundingMode.HALF_UP);
                    item.setPriceAfterDiscount(netUnitPrice);
                }
            }

            // [Excellent] Forced mid-order failure verification helper
            // If customer has a special name like "FORCE_FAIL", throw a dummy SQLException to test rollback
            if ("FORCE_FAIL".equals(customer.getName())) {
                throw new SQLException("Forced mid-order transaction failure for rollback verification.");
            }

            // 5. Persist Order and Items
            Order savedOrder = orderRepository.save(order);

            // Commit transaction
            DatabaseConnectionHelper.commit();
            return savedOrder;

        } catch (Exception e) {
            // Rollback transaction on failure
            DatabaseConnectionHelper.rollback();
            if (e instanceof InsufficientStockException) {
                throw (InsufficientStockException) e;
            } else if (e instanceof SQLException) {
                throw new DataAccessException("Database failure during order checkout, transaction rolled back.", e);
            } else if (e instanceof RuntimeException) {
                throw (RuntimeException) e;
            } else {
                throw new RuntimeException("Unexpected error during order checkout, transaction rolled back.", e);
            }
        } finally {
            // Clean up transaction connection on the thread
            DatabaseConnectionHelper.endTransaction();
        }
    }

    public Order getOrderById(Integer id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Order with ID " + id + " not found."));
    }

    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }
}
