package com.stockpilot.repository;

import com.stockpilot.exception.DataAccessException;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.util.DatabaseConnectionHelper;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrderRepository implements Repository<Order, Integer> {

    @Override
    public Order save(Order order) {
        String sqlOrder = "INSERT INTO orders (customer_id, order_date, total_price, discount_amount, discount_applied, status) VALUES (?, ?, ?, ?, ?, ?)";
        String sqlItem = "INSERT INTO order_items (order_id, product_id, sku, name, quantity, unit_price, price_after_discount) VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement psOrder = conn.prepareStatement(sqlOrder, Statement.RETURN_GENERATED_KEYS);
             PreparedStatement psItem = conn.prepareStatement(sqlItem, Statement.RETURN_GENERATED_KEYS)) {

            // Save order record
            psOrder.setInt(1, order.getCustomerId());
            psOrder.setTimestamp(2, Timestamp.valueOf(order.getOrderDate()));
            psOrder.setBigDecimal(3, order.getTotalPrice());
            psOrder.setBigDecimal(4, order.getDiscountAmount());
            psOrder.setString(5, order.getDiscountApplied());
            psOrder.setString(6, order.getStatus());
            psOrder.executeUpdate();

            try (ResultSet rs = psOrder.getGeneratedKeys()) {
                if (rs.next()) {
                    order.setId(rs.getInt(1));
                }
            }

            // Save each item
            for (OrderItem item : order.getItems()) {
                item.setOrderId(order.getId());
                psItem.setInt(1, item.getOrderId());
                psItem.setInt(2, item.getProductId());
                psItem.setString(3, item.getSku());
                psItem.setString(4, item.getName());
                psItem.setInt(5, item.getQuantity());
                psItem.setBigDecimal(6, item.getUnitPrice());
                psItem.setBigDecimal(7, item.getPriceAfterDiscount());
                psItem.executeUpdate();

                try (ResultSet rs = psItem.getGeneratedKeys()) {
                    if (rs.next()) {
                        item.setId(rs.getInt(1));
                    }
                }
            }

            return order;
        } catch (SQLException e) {
            throw new DataAccessException("Error saving order for customer: " + order.getCustomerId(), e);
        }
    }

    @Override
    public Optional<Order> findById(Integer id) {
        String sqlOrder = "SELECT id, customer_id, order_date, total_price, discount_amount, discount_applied, status FROM orders WHERE id = ?";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sqlOrder)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Order order = mapRowToOrder(rs);
                    order.setItems(findItemsByOrderId(order.getId(), conn));
                    return Optional.of(order);
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Error finding order by ID: " + id, e);
        }
    }

    @Override
    public List<Order> findAll() {
        String sqlOrders = "SELECT id, customer_id, order_date, total_price, discount_amount, discount_applied, status FROM orders";
        List<Order> orders = new ArrayList<>();
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sqlOrders);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Order order = mapRowToOrder(rs);
                order.setItems(findItemsByOrderId(order.getId(), conn));
                orders.add(order);
            }
            return orders;
        } catch (SQLException e) {
            throw new DataAccessException("Error listing all orders.", e);
        }
    }

    @Override
    public void update(Order order) {
        String sqlOrder = "UPDATE orders SET customer_id = ?, order_date = ?, total_price = ?, discount_amount = ?, discount_applied = ?, status = ? WHERE id = ?";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sqlOrder)) {

            ps.setInt(1, order.getCustomerId());
            ps.setTimestamp(2, Timestamp.valueOf(order.getOrderDate()));
            ps.setBigDecimal(3, order.getTotalPrice());
            ps.setBigDecimal(4, order.getDiscountAmount());
            ps.setString(5, order.getDiscountApplied());
            ps.setString(6, order.getStatus());
            ps.setInt(7, order.getId());

            int updated = ps.executeUpdate();
            if (updated == 0) {
                throw new DataAccessException("Failed to update order; no row found with ID: " + order.getId());
            }

            // Sync items (simple approach: delete old ones and re-insert)
            String sqlDeleteItems = "DELETE FROM order_items WHERE order_id = ?";
            try (PreparedStatement psDel = conn.prepareStatement(sqlDeleteItems)) {
                psDel.setInt(1, order.getId());
                psDel.executeUpdate();
            }

            String sqlItem = "INSERT INTO order_items (order_id, product_id, sku, name, quantity, unit_price, price_after_discount) VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement psItem = conn.prepareStatement(sqlItem, Statement.RETURN_GENERATED_KEYS)) {
                for (OrderItem item : order.getItems()) {
                    item.setOrderId(order.getId());
                    psItem.setInt(1, item.getOrderId());
                    psItem.setInt(2, item.getProductId());
                    psItem.setString(3, item.getSku());
                    psItem.setString(4, item.getName());
                    psItem.setInt(5, item.getQuantity());
                    psItem.setBigDecimal(6, item.getUnitPrice());
                    psItem.setBigDecimal(7, item.getPriceAfterDiscount());
                    psItem.executeUpdate();

                    try (ResultSet rs = psItem.getGeneratedKeys()) {
                        if (rs.next()) {
                            item.setId(rs.getInt(1));
                        }
                    }
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error updating order ID: " + order.getId(), e);
        }
    }

    @Override
    public void deleteById(Integer id) {
        String sql = "DELETE FROM orders WHERE id = ?";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Error deleting order by ID: " + id, e);
        }
    }

    private List<OrderItem> findItemsByOrderId(Integer orderId, Connection conn) throws SQLException {
        String sqlItems = "SELECT id, order_id, product_id, sku, name, quantity, unit_price, price_after_discount FROM order_items WHERE order_id = ?";
        List<OrderItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sqlItems)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new OrderItem(
                            rs.getInt("id"),
                            rs.getInt("order_id"),
                            rs.getInt("product_id"),
                            rs.getString("sku"),
                            rs.getString("name"),
                            rs.getInt("quantity"),
                            rs.getBigDecimal("unit_price"),
                            rs.getBigDecimal("price_after_discount")
                    ));
                }
            }
        }
        return items;
    }

    private Order mapRowToOrder(ResultSet rs) throws SQLException {
        return new Order(
                rs.getInt("id"),
                rs.getInt("customer_id"),
                rs.getTimestamp("order_date").toLocalDateTime(),
                rs.getBigDecimal("total_price"),
                rs.getBigDecimal("discount_amount"),
                rs.getString("discount_applied"),
                rs.getString("status")
        );
    }
}
