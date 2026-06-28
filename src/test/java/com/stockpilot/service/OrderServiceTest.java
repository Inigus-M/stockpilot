package com.stockpilot.service;

import com.stockpilot.exception.DataAccessException;
import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.Product;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.util.DatabaseConnectionHelper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class OrderServiceTest {

    private static ProductRepository productRepository;
    private static CustomerRepository customerRepository;
    private static OrderRepository orderRepository;
    private static ProductService productService;
    private static CustomerService customerService;
    private static OrderService orderService;

    @BeforeAll
    public static void setupSuite() {
        // Initialize H2 Database and run schema.sql
        DatabaseConnectionHelper.initializeDatabase();

        productRepository = new ProductRepository();
        customerRepository = new CustomerRepository();
        orderRepository = new OrderRepository();

        productService = new ProductService(productRepository);
        customerService = new CustomerService(customerRepository);
        orderService = new OrderService(orderRepository, productService, customerService);
    }

    @BeforeEach
    public void setupTest() {
        // Clean database tables for test isolation
        try (var conn = DatabaseConnectionHelper.getConnection();
             var stmt = conn.createStatement()) {
            stmt.execute("TRUNCATE TABLE order_items");
            stmt.execute("DELETE FROM orders");
            stmt.execute("DELETE FROM customers");
            stmt.execute("DELETE FROM products");
            stmt.execute("ALTER TABLE products ALTER COLUMN id RESTART WITH 1");
            stmt.execute("ALTER TABLE customers ALTER COLUMN id RESTART WITH 1");
            stmt.execute("ALTER TABLE orders ALTER COLUMN id RESTART WITH 1");
        } catch (Exception e) {
            throw new RuntimeException("Database cleanup failed.", e);
        }
    }

    @Test
    public void testSuccessfulOrderPlacement() throws InsufficientStockException {
        // 1. Setup entities
        Product p = new Product("ELE-1111", "Laptop", "Electronics", BigDecimal.valueOf(1000.00), 5);
        productService.createProduct(p);

        Customer c = new Customer("John Doe", "john@example.com", "0912345678");
        customerService.createCustomer(c);

        // 2. Checkout 2 units of Laptop with 10% discount
        Map<String, Integer> cart = new HashMap<>();
        cart.put("ELE-1111", 2);

        DiscountPolicy discountPolicy = new PercentageDiscount(BigDecimal.valueOf(0.10));
        Order order = orderService.placeOrderSynchronized(c.getId(), cart, discountPolicy);

        // 3. Verifications
        assertNotNull(order.getId());
        assertEquals(c.getId(), order.getCustomerId());
        assertEquals("COMPLETED", order.getStatus());

        // Check stock decremented to 3
        Product updatedProduct = productService.getProductBySku("ELE-1111");
        assertEquals(3, updatedProduct.getStockQuantity());

        // Check pricing totals: Raw total = $2000, discount = $200, net total = $1800
        assertEquals(BigDecimal.valueOf(2000.00).setScale(4), order.getRawTotal().setScale(4));
        assertEquals(BigDecimal.valueOf(200.00).setScale(4), order.getDiscountAmount().setScale(4));
        assertEquals(BigDecimal.valueOf(1800.00).setScale(4), order.getTotalPrice().setScale(4));

        // Check item pricing
        assertEquals(1, order.getItems().size());
        var item = order.getItems().get(0);
        assertEquals(BigDecimal.valueOf(1000.00).setScale(4), item.getUnitPrice().setScale(4));
        assertEquals(BigDecimal.valueOf(900.00).setScale(4), item.getPriceAfterDiscount().setScale(4));
    }

    @Test
    public void testInsufficientStockThrowsException() {
        Product p = new Product("ELE-2222", "Phone", "Electronics", BigDecimal.valueOf(500.00), 1);
        productService.createProduct(p);

        Customer c = new Customer("Jane Doe", "jane@example.com", "0912345678");
        customerService.createCustomer(c);

        Map<String, Integer> cart = new HashMap<>();
        cart.put("ELE-2222", 2); // requesting 2, only 1 available

        assertThrows(InsufficientStockException.class, () -> 
            orderService.placeOrderSynchronized(c.getId(), cart, new NoDiscount())
        );

        // Verify stock remains unmodified
        Product currentProduct = productService.getProductBySku("ELE-2222");
        assertEquals(1, currentProduct.getStockQuantity());

        // Verify no order was saved
        List<Order> orders = orderService.getAllOrders();
        assertTrue(orders.isEmpty());
    }

    @Test
    public void testTransactionRollbackOnForcedFailure() {
        Product p = new Product("ELE-3333", "Tablet", "Electronics", BigDecimal.valueOf(300.00), 10);
        productService.createProduct(p);

        // Customer with special name FORCE_FAIL triggers transaction exception in OrderService
        Customer c = new Customer("FORCE_FAIL", "failer@example.com", "0912345678");
        customerService.createCustomer(c);

        Map<String, Integer> cart = new HashMap<>();
        cart.put("ELE-3333", 3); // request 3 tablets

        assertThrows(DataAccessException.class, () -> 
            orderService.placeOrderSynchronized(c.getId(), cart, new NoDiscount())
        );

        // Verify transaction rollback: stock remains 10 (not decremented to 7)
        Product currentProduct = productService.getProductBySku("ELE-3333");
        assertEquals(10, currentProduct.getStockQuantity());

        // Verify no order record was persisted
        List<Order> orders = orderService.getAllOrders();
        assertTrue(orders.isEmpty());
    }
}
