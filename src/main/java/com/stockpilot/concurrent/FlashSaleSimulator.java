package com.stockpilot.concurrent;

import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Product;
import com.stockpilot.service.CustomerService;
import com.stockpilot.service.NoDiscount;
import com.stockpilot.service.OrderService;
import com.stockpilot.service.ProductService;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class FlashSaleSimulator {
    private final OrderService orderService;
    private final ProductService productService;
    private final CustomerService customerService;

    public FlashSaleSimulator(OrderService orderService, ProductService productService, CustomerService customerService) {
        this.orderService = orderService;
        this.productService = productService;
        this.customerService = customerService;
    }

    /**
     * Runs a simulation with concurrent order requests.
     * Starts with a single limited-stock product and tests either synchronized or unsynchronized mode.
     */
    public String runSimulation(boolean useSynchronization, int threadCount, int initialStock) {
        // 1. Setup a test product
        String sku = "FLA-9999";
        try {
            // Delete if exists
            try {
                Product p = productService.getProductBySku(sku);
                productService.deleteProduct(p.getId());
            } catch (Exception e) {
                // Ignore
            }

            Product product = new Product(sku, "Flash Product", "FlashCategory", BigDecimal.valueOf(100.0), initialStock);
            productService.createProduct(product);
        } catch (Exception e) {
            return "Simulation Setup Failed: " + e.getMessage();
        }

        // 2. Setup a test customer
        String email = "flash_buyer@stockpilot.com";
        Customer customer;
        try {
            customer = customerService.getCustomerByEmail(email);
        } catch (Exception e) {
            customer = new Customer("Flash Buyer", email, "0999888777");
            customer = customerService.createCustomer(customer);
        }

        final Integer cid = customer.getId();
        AtomicInteger successfulOrders = new AtomicInteger(0);
        AtomicInteger failedOrders = new AtomicInteger(0);

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        long startTime = System.currentTimeMillis();

        System.out.printf("Starting Flash Sale Simulation [Sync=%b, Threads=%d, Stock=%d]...%n", 
                useSynchronization, threadCount, initialStock);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                Map<String, Integer> cart = new HashMap<>();
                cart.put(sku, 1); // request 1 item
                try {
                    if (useSynchronization) {
                        orderService.placeOrderSynchronized(cid, cart, new NoDiscount());
                    } else {
                        orderService.placeOrderUnsynchronized(cid, cart, new NoDiscount());
                    }
                    successfulOrders.incrementAndGet();
                } catch (InsufficientStockException e) {
                    failedOrders.incrementAndGet();
                } catch (Exception e) {
                    failedOrders.incrementAndGet();
                    System.err.println("Unexpected simulation error: " + e.getMessage());
                }
            });
        }

        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }

        long duration = System.currentTimeMillis() - startTime;
        
        // Fetch final stock
        int finalStock = 0;
        try {
            finalStock = productService.getProductBySku(sku).getStockQuantity();
        } catch (Exception e) {
            // Ignore
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("=== SIMULATION RESULTS (Sync Mode: %b) ===\n", useSynchronization));
        sb.append(String.format("Initial Stock:      %d\n", initialStock));
        sb.append(String.format("Number of Threads:  %d\n", threadCount));
        sb.append(String.format("Successful Orders:  %d\n", successfulOrders.get()));
        sb.append(String.format("Failed/Rejected:    %d\n", failedOrders.get()));
        sb.append(String.format("Final DB Stock:     %d\n", finalStock));
        sb.append(String.format("Total Time:         %d ms\n", duration));

        int oversoldCount = Math.max(0, successfulOrders.get() - initialStock);
        if (oversoldCount > 0) {
            sb.append(String.format("!!! WARNING: RACE CONDITION DETECTED! Product was oversold by %d unit(s)!\n", oversoldCount));
        } else {
            sb.append("SUCCESS: Thread-safety verified! No overselling occurred.\n");
        }
        sb.append("=========================================\n");

        return sb.toString();
    }
}
