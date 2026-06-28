package com.stockpilot.io;

import com.stockpilot.model.Product;
import com.stockpilot.service.ProductService;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.math.BigDecimal;

public class ProductCsvImporter {
    private final ProductService productService;

    public ProductCsvImporter(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Imports products from a CSV file.
     * CSV Header: sku,name,category,price,stock_quantity
     * If a line is invalid, prints a warning and proceeds.
     */
    public int importProductsFromCsv(String filePath) {
        int successCount = 0;
        int lineNum = 0;

        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = br.readLine()) != null) {
                lineNum++;
                line = line.trim();

                // Skip empty lines
                if (line.isEmpty()) {
                    continue;
                }

                // Skip header
                if (lineNum == 1 && (line.toLowerCase().contains("sku") || line.toLowerCase().contains("category"))) {
                    continue;
                }

                try {
                    // Manual CSV parsing: split by commas.
                    // Handle quoted values if they have commas inside (simple CSV parser)
                    String[] tokens = parseCsvLine(line);
                    if (tokens.length < 5) {
                        System.err.printf("Line %d is malformed (expected 5 columns, got %d): '%s'%n", lineNum, tokens.length, line);
                        continue;
                    }

                    String sku = tokens[0].trim();
                    String name = tokens[1].trim();
                    String category = tokens[2].trim();
                    BigDecimal price = new BigDecimal(tokens[3].trim());
                    int stockQuantity = Integer.parseInt(tokens[4].trim());

                    Product product = new Product(sku, name, category, price, stockQuantity);
                    productService.createProduct(product);
                    successCount++;

                } catch (Exception e) {
                    System.err.printf("Error importing line %d: %s (Content: '%s')%n", lineNum, e.getMessage(), line);
                }
            }
        } catch (IOException e) {
            System.err.println("Fatal: Failed to read CSV file: " + e.getMessage());
        }

        return successCount;
    }

    /**
     * A simple CSV parser that splits by comma, respecting quotes
     */
    private String[] parseCsvLine(String line) {
        // Simple regex split to handle optional quotes.
        // Matches commas that are not inside quotes.
        return line.split(",(?=([^\"]*\"[^\"]*\")*[^\"]*$)");
    }
}
