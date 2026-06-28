package com.stockpilot.io;

import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.service.CustomerService;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

public class DocumentExporter {
    private static final String OUTPUT_DIR = "output";
    private final CustomerService customerService;

    public DocumentExporter(CustomerService customerService) {
        this.customerService = customerService;
    }

    private void ensureOutputDirExists() {
        File dir = new File(OUTPUT_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    /**
     * Exports an order's invoice to a text file.
     */
    public String exportInvoice(Order order) {
        ensureOutputDirExists();
        String fileName = String.format("%s/invoice_order_%d.txt", OUTPUT_DIR, order.getId());

        Customer customer;
        try {
            customer = customerService.getCustomerById(order.getCustomerId());
        } catch (Exception e) {
            customer = new Customer("Unknown Customer", "N/A", "N/A");
            customer.setId(order.getCustomerId());
        }

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {
            writer.write("=========================================================\n");
            writer.write("                     STOCKPILOT INVOICE                  \n");
            writer.write("=========================================================\n");
            writer.write(String.format("Order ID:       %d\n", order.getId()));
            writer.write(String.format("Order Date:     %s\n", order.getOrderDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
            writer.write(String.format("Status:         %s\n", order.getStatus()));
            writer.write("---------------------------------------------------------\n");
            writer.write("CUSTOMER DETAILS:\n");
            writer.write(String.format("Name:           %s\n", customer.getName()));
            writer.write(String.format("Email:          %s\n", customer.getEmail()));
            writer.write(String.format("Phone:          %s\n", customer.getPhone()));
            writer.write("=========================================================\n");
            writer.write(String.format("%-12s %-20s %-5s %-10s %-10s\n", "SKU", "Item Name", "Qty", "Unit Price", "Subtotal"));
            writer.write("---------------------------------------------------------\n");

            for (OrderItem item : order.getItems()) {
                writer.write(String.format("%-12s %-20s %-5d $%-9.2f $%-9.2f\n",
                        item.getSku(),
                        item.getName().length() > 20 ? item.getName().substring(0, 17) + "..." : item.getName(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getSubTotal()
                ));
            }
            writer.write("=========================================================\n");
            writer.write(String.format("Raw Subtotal:                          $%.2f\n", order.getRawTotal()));
            writer.write(String.format("Discount Applied:                      %s\n", order.getDiscountApplied()));
            writer.write(String.format("Discount Deducted:                     -$%.2f\n", order.getDiscountAmount()));
            writer.write(String.format("NET TOTAL DUE:                         $%.2f\n", order.getTotalPrice()));
            writer.write("=========================================================\n");
            writer.write("                  Thank you for your business!           \n");
            writer.write("=========================================================\n");
        } catch (IOException e) {
            System.err.println("Failed to export invoice: " + e.getMessage());
            return null;
        }

        return fileName;
    }

    /**
     * Exports a sales analytics report to a text file.
     */
    public String exportSalesReport(BigDecimal totalRevenue, long orderCount, 
                                     List<Map.Entry<String, Integer>> topProducts, 
                                     Map<String, BigDecimal> categoryRevenue, 
                                     List<Product> lowStockProducts) {
        ensureOutputDirExists();
        String fileName = String.format("%s/sales_report_%s.txt", 
                OUTPUT_DIR, java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")));

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {
            writer.write("=========================================================\n");
            writer.write("                 STOCKPILOT SALES REPORT                 \n");
            writer.write("=========================================================\n");
            writer.write(String.format("Report Generated: %s\n", java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
            writer.write("---------------------------------------------------------\n");
            writer.write("OVERALL SUMMARY:\n");
            writer.write(String.format("Total Revenue:   $%.2f\n", totalRevenue));
            writer.write(String.format("Total Orders:    %d\n", orderCount));
            writer.write("=========================================================\n");
            
            writer.write("TOP BEST-SELLING PRODUCTS:\n");
            writer.write(String.format("%-15s %-10s\n", "SKU", "Units Sold"));
            writer.write("---------------------------------------------------------\n");
            for (Map.Entry<String, Integer> entry : topProducts) {
                writer.write(String.format("%-15s %-10d\n", entry.getKey(), entry.getValue()));
            }
            writer.write("=========================================================\n");

            writer.write("REVENUE BY CATEGORY:\n");
            writer.write(String.format("%-25s %-15s\n", "Category", "Revenue"));
            writer.write("---------------------------------------------------------\n");
            for (Map.Entry<String, BigDecimal> entry : categoryRevenue.entrySet()) {
                writer.write(String.format("%-25s $%-14.2f\n", entry.getKey(), entry.getValue()));
            }
            writer.write("=========================================================\n");

            writer.write("LOW STOCK WARNINGS:\n");
            writer.write(String.format("%-15s %-25s %-10s\n", "SKU", "Product Name", "Stock Qty"));
            writer.write("---------------------------------------------------------\n");
            for (Product p : lowStockProducts) {
                writer.write(String.format("%-15s %-25s %-10d\n", 
                        p.getSku(), 
                        p.getName().length() > 25 ? p.getName().substring(0, 22) + "..." : p.getName(),
                        p.getStockQuantity()));
            }
            writer.write("=========================================================\n");
        } catch (IOException e) {
            System.err.println("Failed to export sales report: " + e.getMessage());
            return null;
        }

        return fileName;
    }
}
