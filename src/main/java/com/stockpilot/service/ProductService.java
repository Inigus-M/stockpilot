package com.stockpilot.service;

import com.stockpilot.exception.ProductNotFoundException;
import com.stockpilot.model.Product;
import com.stockpilot.repository.ProductRepository;
import java.util.List;
import java.util.Optional;

public class ProductService {
    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public Product createProduct(Product product) {
        // Check if SKU already exists
        Optional<Product> existing = productRepository.findBySku(product.getSku());
        if (existing.isPresent()) {
            throw new IllegalArgumentException("Product with SKU '" + product.getSku() + "' already exists.");
        }
        return productRepository.save(product);
    }

    public Product getProductById(Integer id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Product with ID " + id + " not found."));
    }

    public Product getProductBySku(String sku) {
        return productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException("Product with SKU '" + sku + "' not found."));
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public void updateProduct(Product product) {
        // Ensure exists
        getProductById(product.getId());
        productRepository.update(product);
    }

    public void deleteProduct(Integer id) {
        getProductById(id);
        productRepository.deleteById(id);
    }

    public void adjustStock(Integer productId, int quantityChange) {
        Product product = getProductById(productId);
        int newQty = product.getStockQuantity() + quantityChange;
        if (newQty < 0) {
            throw new IllegalArgumentException("Stock quantity cannot fall below zero.");
        }
        product.setStockQuantity(newQty);
        productRepository.update(product);
    }
}
