package com.stockpilot;

import com.stockpilot.concurrent.FlashSaleSimulator;
import com.stockpilot.concurrent.SalesAutoExporter;
import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.io.DocumentExporter;
import com.stockpilot.io.ProductCsvImporter;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.Product;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.service.*;
import com.stockpilot.util.DatabaseConnectionHelper;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class Main {
    private static ProductService productService;
    private static CustomerService customerService;
    private static OrderService orderService;
    private static ReportService reportService;
    private static ProductCsvImporter csvImporter;
    private static DocumentExporter documentExporter;
    private static FlashSaleSimulator flashSaleSimulator;
    private static SalesAutoExporter autoExporter;
    private static boolean autoExporterActive = false;

    public static void main(String[] args) {
        System.out.println("=========================================================");
        System.out.println("             StockPilot Inventory & Order System         ");
        System.out.println("=========================================================");

        // 1. Initialize Database Schema
        try {
            DatabaseConnectionHelper.initializeDatabase();
        } catch (Exception e) {
            System.err.println("Fatal: Database initialization failed! " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }

        // 2. Wire Layers (Dependency Injection)
        ProductRepository productRepo = new ProductRepository();
        CustomerRepository customerRepo = new CustomerRepository();
        OrderRepository orderRepo = new OrderRepository();

        productService = new ProductService(productRepo);
        customerService = new CustomerService(customerRepo);
        orderService = new OrderService(orderRepo, productService, customerService);
        reportService = new ReportService(orderService, productService);

        csvImporter = new ProductCsvImporter(productService);
        documentExporter = new DocumentExporter(customerService);
        flashSaleSimulator = new FlashSaleSimulator(orderService, productService, customerService);
        autoExporter = new SalesAutoExporter(reportService, documentExporter, 30); // 30 seconds interval

        // 3. Seed initial customer if none exists
        seedInitialData();

        // 4. Start CLI Loop
        Scanner scanner = new Scanner(System.in);
        boolean exit = false;

        while (!exit) {
            showMainMenu();
            String choice = scanner.nextLine().trim();
            try {
                switch (choice) {
                    case "1":
                        handleProductMenu(scanner);
                        break;
                    case "2":
                        handleCustomerMenu(scanner);
                        break;
                    case "3":
                        handleOrderCheckout(scanner);
                        break;
                    case "4":
                        handleReportsMenu(scanner);
                        break;
                    case "5":
                        handleCsvImport(scanner);
                        break;
                    case "6":
                        handleConcurrencySimulation(scanner);
                        break;
                    case "7":
                        toggleAutoExporter();
                        break;
                    case "8":
                        exit = true;
                        break;
                    default:
                        System.out.println("Invalid selection. Please choose 1-8.");
                }
            } catch (Exception e) {
                System.err.println("Error: " + e.getMessage());
            }
        }

        // Cleanup on exit
        if (autoExporterActive) {
            autoExporter.shutdown();
        }
        System.out.println("Thank you for using StockPilot. Goodbye!");
    }

    private static void seedInitialData() {
        try {
            if (customerService.getAllCustomers().isEmpty()) {
                System.out.println("No customers found. Seeding a default cash customer...");
                customerService.createCustomer(new Customer("Retail Cash Store", "cash@retail.com", "0900000000"));
                customerService.createCustomer(new Customer("Elite Store LLC", "elite@elitestore.com", "0987654321"));
            }
        } catch (Exception e) {
            System.err.println("Seeding initial data warning: " + e.getMessage());
        }
    }

    private static void showMainMenu() {
        System.out.println("\n--- MAIN MENU ---");
        System.out.println("1. Product & Inventory Management");
        System.out.println("2. Customer Management");
        System.out.println("3. Order Processing (Checkout)");
        System.out.println("4. Sales Reports & Analytics");
        System.out.println("5. Import Catalog from CSV");
        System.out.println("6. Run Flash Sale Simulation (Concurrency)");
        System.out.printf("7. Toggle Auto-Export scheduler (Currently: %s)%n", autoExporterActive ? "ACTIVE" : "INACTIVE");
        System.out.println("8. Exit Application");
        System.out.print("Select an option (1-8): ");
    }

    // --- Module Handlers ---

    private static void handleProductMenu(Scanner scanner) {
        System.out.println("\n--- PRODUCT MANAGEMENT ---");
        System.out.println("1. List All Products");
        System.out.println("2. Find Product by SKU");
        System.out.println("3. Add New Product");
        System.out.println("4. Adjust Product Stock Level");
        System.out.println("5. Delete Product");
        System.out.print("Choose option (1-5): ");
        String sub = scanner.nextLine().trim();

        switch (sub) {
            case "1":
                List<Product> products = productService.getAllProducts();
                if (products.isEmpty()) {
                    System.out.println("Catalog is empty.");
                } else {
                    System.out.println("\nPRODUCT CATALOG:");
                    System.out.printf("%-5s %-12s %-25s %-15s %-10s %-10s%n", "ID", "SKU", "Name", "Category", "Price", "Stock");
                    System.out.println("--------------------------------------------------------------------------------");
                    for (Product p : products) {
                        System.out.printf("%-5d %-12s %-25s %-15s $%-9.2f %-10d%n",
                                p.getId(), p.getSku(), p.getName(), p.getCategory(), p.getPrice(), p.getStockQuantity());
                    }
                }
                break;
            case "2":
                System.out.print("Enter SKU (e.g. ELE-1000): ");
                String sku = scanner.nextLine().trim();
                Product p = productService.getProductBySku(sku);
                System.out.println("Found: " + p);
                break;
            case "3":
                System.out.print("Enter SKU (e.g. AAA-1234): ");
                String newSku = scanner.nextLine().trim();
                System.out.print("Enter Product Name: ");
                String name = scanner.nextLine().trim();
                System.out.print("Enter Category: ");
                String category = scanner.nextLine().trim();
                System.out.print("Enter Price (e.g. 45.99): ");
                BigDecimal price = new BigDecimal(scanner.nextLine().trim());
                System.out.print("Enter Initial Stock Quantity: ");
                int stock = Integer.parseInt(scanner.nextLine().trim());

                Product newProduct = new Product(newSku, name, category, price, stock);
                Product saved = productService.createProduct(newProduct);
                System.out.println("Product successfully added: " + saved);
                break;
            case "4":
                System.out.print("Enter Product ID: ");
                int prodId = Integer.parseInt(scanner.nextLine().trim());
                System.out.print("Enter quantity to add/subtract (negative to subtract): ");
                int change = Integer.parseInt(scanner.nextLine().trim());
                productService.adjustStock(prodId, change);
                System.out.println("Stock updated successfully.");
                break;
            case "5":
                System.out.print("Enter Product ID to delete: ");
                int delId = Integer.parseInt(scanner.nextLine().trim());
                productService.deleteProduct(delId);
                System.out.println("Product deleted successfully.");
                break;
            default:
                System.out.println("Invalid selection.");
        }
    }

    private static void handleCustomerMenu(Scanner scanner) {
        System.out.println("\n--- CUSTOMER MANAGEMENT ---");
        System.out.println("1. List All Customers");
        System.out.println("2. Add Customer");
        System.out.print("Choose option (1-2): ");
        String sub = scanner.nextLine().trim();

        switch (sub) {
            case "1":
                List<Customer> list = customerService.getAllCustomers();
                if (list.isEmpty()) {
                    System.out.println("No customers registered.");
                } else {
                    System.out.printf("%-5s %-25s %-30s %-15s%n", "ID", "Name", "Email", "Phone");
                    System.out.println("-----------------------------------------------------------------------------");
                    for (Customer c : list) {
                        System.out.printf("%-5d %-25s %-30s %-15s%n", c.getId(), c.getName(), c.getEmail(), c.getPhone());
                    }
                }
                break;
            case "2":
                System.out.print("Enter Customer Name: ");
                String name = scanner.nextLine().trim();
                System.out.print("Enter Email: ");
                String email = scanner.nextLine().trim();
                System.out.print("Enter Phone: ");
                String phone = scanner.nextLine().trim();

                Customer saved = customerService.createCustomer(new Customer(name, email, phone));
                System.out.println("Customer registered: " + saved);
                break;
            default:
                System.out.println("Invalid selection.");
        }
    }

    private static void handleOrderCheckout(Scanner scanner) throws InsufficientStockException {
        System.out.println("\n--- PLACE ORDER / CHECKOUT ---");
        System.out.print("Enter Customer Email: ");
        String email = scanner.nextLine().trim();
        Customer customer = customerService.getCustomerByEmail(email);
        System.out.println("Customer found: " + customer.getName());

        Map<String, Integer> cart = new HashMap<>();
        boolean adding = true;

        while (adding) {
            System.out.print("Enter Product SKU to add to cart: ");
            String sku = scanner.nextLine().trim();
            // Dry run lookup to ensure SKU is valid and exists
            Product product = productService.getProductBySku(sku);
            System.out.printf("Product: %s (Available stock: %d)%n", product.getName(), product.getStockQuantity());
            
            System.out.print("Enter quantity to buy: ");
            int qty = Integer.parseInt(scanner.nextLine().trim());
            if (qty <= 0) {
                System.out.println("Quantity must be positive.");
                continue;
            }

            cart.put(sku, cart.getOrDefault(sku, 0) + qty);

            System.out.print("Add more items? (y/n): ");
            String ans = scanner.nextLine().trim().toLowerCase();
            if (!"y".equals(ans)) {
                adding = false;
            }
        }

        if (cart.isEmpty()) {
            System.out.println("Cart is empty. Checkout aborted.");
            return;
        }

        // Apply Discount Policy
        System.out.println("\nSelect Discount Policy:");
        System.out.println("1. No Discount");
        System.out.println("2. Percentage Discount (10% off)");
        System.out.println("3. Bulk Discount (10% off if total items >= 5)");
        System.out.print("Choose option (1-3): ");
        String policyChoice = scanner.nextLine().trim();

        DiscountPolicy discountPolicy;
        switch (policyChoice) {
            case "2":
                discountPolicy = new PercentageDiscount(BigDecimal.valueOf(0.10));
                break;
            case "3":
                discountPolicy = new BulkDiscount(5, BigDecimal.valueOf(0.10));
                break;
            case "1":
            default:
                discountPolicy = new NoDiscount();
        }

        // Perform Checkout
        Order order = orderService.placeOrderSynchronized(customer.getId(), cart, discountPolicy);
        System.out.println("\nOrder Placed Successfully!");
        System.out.println(order);

        // Export Invoice
        String path = documentExporter.exportInvoice(order);
        if (path != null) {
            System.out.println("Invoice successfully exported to: " + path);
        }
    }

    private static void handleReportsMenu(Scanner scanner) {
        LocalDateTime start = LocalDateTime.now().minusYears(1);
        LocalDateTime end = LocalDateTime.now().plusDays(1);

        System.out.println("\n--- SALES REPORTS & ANALYTICS ---");
        System.out.println("1. View Dashboard Report in Console");
        System.out.println("2. Export Dashboard Report to File");
        System.out.print("Choose option (1-2): ");
        String sub = scanner.nextLine().trim();

        BigDecimal totalRevenue = reportService.getTotalRevenue(start, end);
        long orderCount = reportService.getOrderCount(start, end);
        var topProducts = reportService.getTopNBestSellingProducts(5);
        var categoryRevenue = reportService.getRevenueByCategory();
        var lowStock = reportService.getLowStockProducts(10); // threshold 10

        if ("1".equals(sub)) {
            System.out.println("\n=========================================================");
            System.out.println("                 CONSOLE SALES REPORT                    ");
            System.out.println("=========================================================");
            System.out.printf("Total Revenue (past year):  $%.2f%n", totalRevenue);
            System.out.printf("Total Orders placed:        %d%n", orderCount);
            System.out.println("---------------------------------------------------------");
            System.out.println("TOP 5 BEST-SELLING PRODUCTS:");
            for (var entry : topProducts) {
                System.out.printf(" - SKU: %-15s Sold: %d units%n", entry.getKey(), entry.getValue());
            }
            System.out.println("---------------------------------------------------------");
            System.out.println("REVENUE BY CATEGORY:");
            for (var entry : categoryRevenue.entrySet()) {
                System.out.printf(" - %-20s : $%.2f%n", entry.getKey(), entry.getValue());
            }
            System.out.println("---------------------------------------------------------");
            System.out.println("LOW STOCK PRODUCTS (<10 quantity):");
            if (lowStock.isEmpty()) {
                System.out.println(" All products have sufficient stock.");
            } else {
                for (Product p : lowStock) {
                    System.out.printf(" - ID: %-4d SKU: %-10s Name: %-20s Stock: %d%n",
                            p.getId(), p.getSku(), p.getName(), p.getStockQuantity());
                }
            }
            System.out.println("=========================================================");
        } else if ("2".equals(sub)) {
            String path = documentExporter.exportSalesReport(totalRevenue, orderCount, topProducts, categoryRevenue, lowStock);
            if (path != null) {
                System.out.println("Sales report exported successfully to: " + path);
            }
        } else {
            System.out.println("Invalid selection.");
        }
    }

    private static void handleCsvImport(Scanner scanner) {
        System.out.print("Enter path to products CSV file (default 'products.csv'): ");
        String path = scanner.nextLine().trim();
        if (path.isEmpty()) {
            path = "products.csv";
        }

        File file = new File(path);
        if (!file.exists()) {
            System.err.println("Error: File not found at " + file.getAbsolutePath());
            return;
        }

        System.out.println("Importing from file: " + file.getAbsolutePath() + "...");
        int count = csvImporter.importProductsFromCsv(path);
        System.out.printf("CSV catalog import complete. Successfully imported %d products.%n", count);
    }

    private static void handleConcurrencySimulation(Scanner scanner) {
        System.out.println("\n--- CONCURRENCY FLASH SALE SIMULATION ---");
        System.out.println("This test runs concurrent checkout requests on a limited stock product.");
        System.out.print("1. RUN WITHOUT SYNCHRONIZATION (demonstrate race condition)\n");
        System.out.print("2. RUN WITH SYNCHRONIZATION (demonstrate fix)\n");
        System.out.print("Choose mode (1-2): ");
        String mode = scanner.nextLine().trim();
        boolean useSync = "2".equals(mode);

        System.out.print("Enter initial stock quantity (default 10): ");
        String stockStr = scanner.nextLine().trim();
        int initialStock = stockStr.isEmpty() ? 10 : Integer.parseInt(stockStr);

        System.out.print("Enter number of concurrent threads/orders (default 20): ");
        String threadStr = scanner.nextLine().trim();
        int threads = threadStr.isEmpty() ? 20 : Integer.parseInt(threadStr);

        String result = flashSaleSimulator.runSimulation(useSync, threads, initialStock);
        System.out.println("\n" + result);
    }

    private static void toggleAutoExporter() {
        if (autoExporterActive) {
            autoExporter.shutdown();
            autoExporterActive = false;
            System.out.println("Background sales auto-exporter is now INACTIVE.");
        } else {
            autoExporter.start();
            autoExporterActive = true;
            System.out.println("Background sales auto-exporter is now ACTIVE.");
        }
    }
}
