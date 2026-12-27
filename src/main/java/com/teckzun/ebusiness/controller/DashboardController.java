package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.dto.DashboardStats;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.ProductRepository;
import com.teckzun.ebusiness.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*", maxAge = 3600)
@PreAuthorize("hasRole('ADMIN')") // Secures the endpoint so only Admins can view stats
public class DashboardController {

    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;

    public DashboardController(ProductRepository productRepository, UserRepository userRepository, OrderRepository orderRepository) {
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
    }

    @GetMapping("/stats")
    public ResponseEntity<DashboardStats> getDashboardStats() {
        // 1. Get Total Sales safely (CRITICAL: Handles null if the database has no orders yet)
        BigDecimal totalSales = orderRepository.getTotalSales();
        if (totalSales == null) {
            totalSales = BigDecimal.ZERO;
        }

        // 2. Get Counts
        long totalOrders = orderRepository.count();
        long totalProducts = productRepository.count();
        long totalCustomers = userRepository.count();
        // Note: If you only want to count "Users" (not Admins), you would need a custom query in UserRepository.
        // For now, this counts all accounts.

        DashboardStats stats = new DashboardStats(totalSales, totalOrders, totalProducts, totalCustomers);
        return ResponseEntity.ok(stats);
    }
}