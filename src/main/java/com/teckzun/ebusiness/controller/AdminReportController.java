package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.model.Product;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.ProductRepository;
import com.teckzun.ebusiness.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    public AdminReportController(UserRepository userRepository, OrderRepository orderRepository, ProductRepository productRepository) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    // 1. Daily Registered Users (Last 30 Days)
    @GetMapping("/registrations")
    public ResponseEntity<?> getDailyRegistrations() {
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        List<User> recentUsers = userRepository.findByCreatedAtAfter(thirtyDaysAgo);

        // Group by Date and count
        Map<String, Long> groupedData = recentUsers.stream()
                .filter(u -> u.getCreatedAt() != null)
                .collect(Collectors.groupingBy(
                        u -> u.getCreatedAt().toLocalDate().toString(),
                        TreeMap::new, // TreeMap keeps the dates sorted
                        Collectors.counting()
                ));

        return ResponseEntity.ok(Map.of("labels", groupedData.keySet(), "data", groupedData.values()));
    }

    private boolean isCancelled(Order order) {
        return order.getStatus() != null && "Cancelled".equalsIgnoreCase(order.getStatus());
    }

    // 2. Sales Revenue Trend (Last 30 Days) - excludes Cancelled orders, uses BigDecimal
    @GetMapping("/sales-trend")
    public ResponseEntity<?> getSalesTrend() {
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        List<Order> recentOrders = orderRepository.findByOrderDateAfter(thirtyDaysAgo);

        // Group by Date and sum Total Amount with BigDecimal precision
        Map<String, BigDecimal> groupedData = recentOrders.stream()
                .filter(o -> o.getOrderDate() != null && o.getTotalAmount() != null && !isCancelled(o))
                .collect(Collectors.groupingBy(
                        o -> o.getOrderDate().toLocalDate().toString(),
                        TreeMap::new,
                        Collectors.reducing(BigDecimal.ZERO, Order::getTotalAmount, BigDecimal::add)
                ));

        return ResponseEntity.ok(Map.of("labels", groupedData.keySet(), "data", groupedData.values()));
    }

    // 3. Most Popular / Top Selling Products
    @GetMapping("/top-products")
    public ResponseEntity<?> getTopProducts() {
        List<Product> topProducts = productRepository.findTop5ByOrderBySoldQuantityDesc();

        List<String> labels = topProducts.stream().map(Product::getName).collect(Collectors.toList());
        List<Integer> data = topProducts.stream().map(Product::getSoldQuantity).collect(Collectors.toList());

        return ResponseEntity.ok(Map.of("labels", labels, "data", data));
    }

    // 4. Order Status Distribution (For Pie Chart)
    @GetMapping("/order-status")
    public ResponseEntity<?> getOrderStatusDistribution() {
        List<Order> allOrders = orderRepository.findAll();

        Map<String, Long> groupedData = allOrders.stream()
                .filter(o -> o.getStatus() != null)
                .collect(Collectors.groupingBy(Order::getStatus, Collectors.counting()));

        return ResponseEntity.ok(Map.of("labels", groupedData.keySet(), "data", groupedData.values()));
    }

    // 5. Low Stock Alerts
    @GetMapping("/low-stock")
    public ResponseEntity<List<Product>> getLowStockProducts() {
        // Fetch products with less than 10 items in stock
        return ResponseEntity.ok(productRepository.findByStockQuantityLessThan(10));
    }

    // ==========================================
    // 6. NEW ENDPOINT: FILTER BY SPECIFIC MONTH
    // ==========================================
    @GetMapping("/monthly-data")
    public ResponseEntity<?> getMonthlyData(@RequestParam("month") String yearMonth) {
        try {
            // Parse "YYYY-MM" format from frontend (e.g., "2026-03")
            int year = Integer.parseInt(yearMonth.split("-")[0]);
            int month = Integer.parseInt(yearMonth.split("-")[1]);

            // Filter Orders by year and month
            List<Order> monthlyOrders = orderRepository.findAll().stream()
                    .filter(o -> o.getOrderDate() != null &&
                            o.getOrderDate().getYear() == year &&
                            o.getOrderDate().getMonthValue() == month)
                    .collect(Collectors.toList());

            // Filter Users by year and month
            List<User> monthlyUsers = userRepository.findAll().stream()
                    .filter(u -> u.getCreatedAt() != null &&
                            u.getCreatedAt().getYear() == year &&
                            u.getCreatedAt().getMonthValue() == month)
                    .collect(Collectors.toList());

            // Calculate Total Revenue for the month (excluding Cancelled orders, using BigDecimal)
            BigDecimal totalRevenue = monthlyOrders.stream()
                    .filter(o -> o.getTotalAmount() != null && !isCancelled(o))
                    .map(Order::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            long cancelledOrders = monthlyOrders.stream()
                    .filter(this::isCancelled)
                    .count();

            // Format orders safely for frontend display and CSV download
            List<Map<String, Object>> orderDetails = monthlyOrders.stream().map(o -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", o.getId());
                map.put("date", o.getOrderDate().toLocalDate().toString());
                map.put("amount", o.getTotalAmount());
                map.put("status", o.getStatus());
                return map;
            }).collect(Collectors.toList());

            return ResponseEntity.ok(Map.of(
                    "totalRevenue", totalRevenue,
                    "totalOrders", monthlyOrders.size(),
                    "cancelledOrders", cancelledOrders,
                    "newCustomers", monthlyUsers.size(),
                    "orders", orderDetails
            ));

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid request format. Expected YYYY-MM."));
        }
    }
}