package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.repository.OrderRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/orders")
@CrossOrigin(origins = "*", maxAge = 3600)
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private final OrderRepository orderRepository;

    public AdminOrderController(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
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
}