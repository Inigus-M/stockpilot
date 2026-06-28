package com.stockpilot.concurrent;

import com.stockpilot.io.DocumentExporter;
import com.stockpilot.service.ReportService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SalesAutoExporter {
    private final ReportService reportService;
    private final DocumentExporter documentExporter;
    private ScheduledExecutorService scheduler;
    private final int intervalSeconds;
    private boolean running = false;

    public SalesAutoExporter(ReportService reportService, DocumentExporter documentExporter, int intervalSeconds) {
        this.reportService = reportService;
        this.documentExporter = documentExporter;
        this.intervalSeconds = intervalSeconds;
    }

    /**
     * Starts the scheduled background auto-exporter.
     */
    public synchronized void start() {
        if (running) {
            return;
        }

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "sales-auto-exporter");
            t.setDaemon(true); // run as daemon thread so it won't block JVM exit
            return t;
        });

        scheduler.scheduleAtFixedRate(this::exportSnapshot, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
        running = true;
        System.out.printf("[Scheduler] Background sales auto-exporter started (interval: %d seconds).%n", intervalSeconds);
    }

    /**
     * Shuts down the scheduler gracefully.
     */
    public synchronized void shutdown() {
        if (!running || scheduler == null) {
            return;
        }

        System.out.println("[Scheduler] Shutting down sales auto-exporter background thread...");
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        running = false;
        System.out.println("[Scheduler] Background auto-exporter stopped.");
    }

    private void exportSnapshot() {
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime startOfTime = LocalDateTime.of(2000, 1, 1, 0, 0);

            BigDecimal totalRevenue = reportService.getTotalRevenue(startOfTime, now);
            long orderCount = reportService.getOrderCount(startOfTime, now);
            var topProducts = reportService.getTopNBestSellingProducts(5);
            var categoryRevenue = reportService.getRevenueByCategory();
            var lowStockProducts = reportService.getLowStockProducts(10); // threshold 10

            String filePath = documentExporter.exportSalesReport(
                    totalRevenue, orderCount, topProducts, categoryRevenue, lowStockProducts);
            
            if (filePath != null) {
                System.out.printf("[AutoExporter] Sales snapshot auto-exported to: %s%n", filePath);
            }
        } catch (Exception e) {
            System.err.println("[AutoExporter Error] Failed to auto-export sales snapshot: " + e.getMessage());
        }
    }
}
