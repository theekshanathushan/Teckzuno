package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.model.Product;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RestController
@RequestMapping("/api/admin/orders")
@CrossOrigin(origins = "*", maxAge = 3600)
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private static final Set<String> ALLOWED_STATUSES = Set.of(
            "Pending", "Processing", "Shipped", "Delivered", "Completed", "Cancelled"
    );

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    public AdminOrderController(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    // 1. Get all orders for the table
    @GetMapping
    public ResponseEntity<List<Order>> getAllOrders() {
        return ResponseEntity.ok(orderRepository.findAll());
    }

    // 2. Get statistics for the top cards
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Long>> getOrderStats() {
        List<Order> allOrders = orderRepository.findAll();

        long total = allOrders.size();
        long pending = allOrders.stream().filter(o -> "Pending".equalsIgnoreCase(o.getStatus())).count();
        long processing = allOrders.stream().filter(o -> "Processing".equalsIgnoreCase(o.getStatus())).count();
        long completed = allOrders.stream().filter(o -> "Completed".equalsIgnoreCase(o.getStatus()) || "Delivered".equalsIgnoreCase(o.getStatus())).count();

        Map<String, Long> stats = new HashMap<>();
        stats.put("total", total);
        stats.put("pending", pending);
        stats.put("processing", processing);
        stats.put("completed", completed);

        return ResponseEntity.ok(stats);
    }

    // 3. Update order status (restores product stock when cancelled)
    @PatchMapping("/{id}/status")
    @Transactional
    public ResponseEntity<?> updateOrderStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String requestedStatus = body != null ? body.get("status") : null;
        if (requestedStatus == null || requestedStatus.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Status is required."));
        }

        Optional<String> matchedStatus = ALLOWED_STATUSES.stream()
                .filter(s -> s.equalsIgnoreCase(requestedStatus.trim()))
                .findFirst();

        if (matchedStatus.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid status. Allowed values: " + ALLOWED_STATUSES));
        }

        Optional<Order> orderOpt = orderRepository.findById(id);
        if (orderOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Order not found."));
        }

        Order order = orderOpt.get();
        String newStatus = matchedStatus.get();
        String previousStatus = order.getStatus();

        // Restore stock if transitioning into Cancelled for the first time
        if ("Cancelled".equalsIgnoreCase(newStatus) && !"Cancelled".equalsIgnoreCase(previousStatus)) {
            if (order.getProductId() != null) {
                productRepository.findById(order.getProductId()).ifPresent(product -> {
                    int qty = (order.getQuantity() != null && order.getQuantity() > 0) ? order.getQuantity() : 1;
                    product.setStockQuantity(product.getStockQuantity() + qty);
                    product.setSoldQuantity(Math.max(0, product.getSoldQuantity() - qty));
                    productRepository.save(product);
                });
            }
        }

        order.setStatus(newStatus);
        return ResponseEntity.ok(orderRepository.save(order));
    }
}
