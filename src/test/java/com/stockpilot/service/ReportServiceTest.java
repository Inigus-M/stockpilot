package com.stockpilot.service;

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

public class ReportServiceTest {

    private static ProductRepository productRepository;
    private static CustomerRepository customerRepository;
    private static OrderRepository orderRepository;
    private static ProductService productService;
    private static CustomerService customerService;
    private static OrderService orderService;
    private static ReportService reportService;

    @BeforeAll
    public static void setupSuite() {
        DatabaseConnectionHelper.initializeDatabase();

        productRepository = new ProductRepository();
        customerRepository = new CustomerRepository();
        orderRepository = new OrderRepository();

        productService = new ProductService(productRepository);
        customerService = new CustomerService(customerRepository);
        orderService = new OrderService(orderRepository, productService, customerService);
        reportService = new ReportService(orderService, productService);
    }

    @BeforeEach
    public void setupTest() {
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
    public void testSalesReports() throws InsufficientStockException {
        // 1. Seed Products
        Product laptop = new Product("ELE-1000", "Laptop", "Electronics", BigDecimal.valueOf(1000.00), 10);
        Product mouse = new Product("ELE-2000", "Mouse", "Electronics", BigDecimal.valueOf(50.00), 50);
        Product apple = new Product("GRO-1000", "Apple", "Groceries", BigDecimal.valueOf(2.00), 100);
        
        productService.createProduct(laptop);
        productService.createProduct(mouse);
        productService.createProduct(apple);

        // 2. Seed Customer
        Customer c = new Customer("Alice Smith", "alice@example.com", "0912345678");
        customerService.createCustomer(c);

        // 3. Place order 1: 1 Laptop + 2 Mice (Raw total = 1000 + 100 = 1100, 10% off percentage discount = $110, net total = $990)
        Map<String, Integer> cart1 = new HashMap<>();
        cart1.put("ELE-1000", 1);
        cart1.put("ELE-2000", 2);
        orderService.placeOrderSynchronized(c.getId(), cart1, new PercentageDiscount(BigDecimal.valueOf(0.10)));

        // Place order 2: 20 Apples (Raw total = 40, bulk discount for >= 5 items: 10% off = $4, net total = $36)
        Map<String, Integer> cart2 = new HashMap<>();
        cart2.put("GRO-1000", 20);
        orderService.placeOrderSynchronized(c.getId(), cart2, new BulkDiscount(5, BigDecimal.valueOf(0.10)));

        // 4. Test Metrics
        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now().plusDays(1);

        // Total Revenue = 990 + 36 = 1026
        BigDecimal totalRevenue = reportService.getTotalRevenue(start, end);
        assertEquals(BigDecimal.valueOf(1026.00).setScale(4), totalRevenue.setScale(4));

        // Order count = 2
        long count = reportService.getOrderCount(start, end);
        assertEquals(2, count);

        // Category breakdown: Electronics = $990, Groceries = $36
        Map<String, BigDecimal> categoryRevenue = reportService.getRevenueByCategory();
        assertEquals(BigDecimal.valueOf(990.00).setScale(4), categoryRevenue.get("Electronics").setScale(4));
        assertEquals(BigDecimal.valueOf(36.00).setScale(4), categoryRevenue.get("Groceries").setScale(4));

        // Top best sellers: Apple (20 units), Mouse (2 units), Laptop (1 unit)
        var bestSellers = reportService.getTopNBestSellingProducts(2);
        assertEquals(2, bestSellers.size());
        assertEquals("GRO-1000", bestSellers.get(0).getKey()); // Apple has 20 units
        assertEquals(Integer.valueOf(20), bestSellers.get(0).getValue());
        assertEquals("ELE-2000", bestSellers.get(1).getKey()); // Mouse has 2 units
        assertEquals(Integer.valueOf(2), bestSellers.get(1).getValue());

        // Low stock: Laptop has 9 units left (threshold 10), groceries has 80 left, mouse has 48 left.
        // Laptop should be in low stock if threshold is 10.
        List<Product> lowStock = reportService.getLowStockProducts(10);
        assertEquals(1, lowStock.size());
        assertEquals("ELE-1000", lowStock.get(0).getSku());
    }
}
