package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.dto.PageResponse;
import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.service.OrderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private final OrderRepository orderRepository;
    private final OrderService orderService;

    public AdminOrderController(OrderRepository orderRepository, OrderService orderService) {
        this.orderRepository = orderRepository;
        this.orderService = orderService;
    }

    // 1. Get all orders (legacy endpoint kept for existing Admin UI)
    @GetMapping
    public ResponseEntity<List<Order>> getAllOrders() {
        return ResponseEntity.ok(orderRepository.findAll());
    }

    // 1.5 Paginated & filterable orders endpoint (scalable)
    @GetMapping("/paged")
    public ResponseEntity<PageResponse<Order>> getPagedOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "orderDate"));
        if (status != null && !status.isBlank()) {
            return ResponseEntity.ok(PageResponse.from(orderRepository.findByStatusIgnoreCase(status.trim(), pageable)));
        }
        return ResponseEntity.ok(PageResponse.from(orderRepository.findAll(pageable)));
    }

    // 2. Get statistics for the top cards
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Long>> getOrderStats() {
        List<Order> allOrders = orderRepository.findAll();

        long total = allOrders.size();
        long pending = allOrders.stream().filter(o -> "Pending".equalsIgnoreCase(o.getStatus())).count();
        long processing = allOrders.stream().filter(o -> "Processing".equalsIgnoreCase(o.getStatus())).count();
        long completed = allOrders.stream().filter(o -> "Completed".equalsIgnoreCase(o.getStatus()) || "Delivered".equalsIgnoreCase(o.getStatus())).count();
        long cancelled = allOrders.stream().filter(o -> "Cancelled".equalsIgnoreCase(o.getStatus())).count();

        Map<String, Long> stats = new HashMap<>();
        stats.put("total", total);
        stats.put("pending", pending);
        stats.put("processing", processing);
        stats.put("completed", completed);
        stats.put("cancelled", cancelled);

        return ResponseEntity.ok(stats);
    }

    // 3. Update order status with strict state machine (prevents reopening Cancelled & phantom stock)
    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateOrderStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String requestedStatus = body != null ? body.get("status") : null;
        if (requestedStatus == null || requestedStatus.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Status is required."));
        }
        return ResponseEntity.ok(orderService.updateStatusByAdmin(id, requestedStatus));
    }
}
