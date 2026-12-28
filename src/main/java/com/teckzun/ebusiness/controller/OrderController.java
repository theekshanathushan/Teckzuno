package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.dto.OrderCreateRequest;
import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.UserRepository;
import com.teckzun.ebusiness.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final OrderService orderService;

    public OrderController(OrderRepository orderRepository,
                           UserRepository userRepository,
                           OrderService orderService) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.orderService = orderService;
    }

    private Optional<User> getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        return userRepository.findByEmail(authentication.getName());
    }

    private boolean isAdmin(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    // 1. Process Checkout: supports both single-item and multi-item payloads + Idempotency-Key
    @PostMapping
    public ResponseEntity<?> createOrder(
            @Valid @RequestBody OrderCreateRequest orderRequest,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {
        Optional<User> userOpt = getAuthenticatedUser(authentication);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Authentication required to place an order."));
        }

        OrderService.OrderCreationResult result = orderService.createOrder(orderRequest, userOpt.get(), idempotencyKey);
        HttpStatus status = result.duplicate() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(result.order());
    }

    // 2. My Orders Page: Get all orders belonging to a specific user (self or ADMIN only)
    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getUserOrders(@PathVariable Long userId, Authentication authentication) {
        Optional<User> userOpt = getAuthenticatedUser(authentication);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Authentication required."));
        }

        if (!isAdmin(authentication) && !userOpt.get().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "Access denied: you can only view your own orders."));
        }

        List<Order> userOrders = orderRepository.findByUserId(userId);
        return ResponseEntity.ok(userOrders);
    }

    // 2.5 Order Details Page: Get a specific order by its ID (owner or ADMIN only)
    @GetMapping("/{orderId}")
    public ResponseEntity<?> getOrderById(@PathVariable Long orderId, Authentication authentication) {
        Optional<User> userOpt = getAuthenticatedUser(authentication);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Authentication required."));
        }

        Optional<Order> orderOpt = orderRepository.findById(orderId);
        if (orderOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Order not found."));
        }

        Order order = orderOpt.get();
        if (!isAdmin(authentication) && !userOpt.get().getId().equals(order.getUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "Access denied: you can only view your own orders."));
        }

        return ResponseEntity.ok(order);
    }

    // 3. Complete Order: Customer can confirm completion only after Delivered; Admin after Shipped/Delivered
    @PutMapping("/{orderId}/complete")
    public ResponseEntity<?> completeOrder(@PathVariable Long orderId, Authentication authentication) {
        Optional<User> userOpt = getAuthenticatedUser(authentication);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Authentication required."));
        }

        Order updatedOrder = orderService.completeOrder(orderId, userOpt.get(), isAdmin(authentication));
        return ResponseEntity.ok(updatedOrder);
    }

    // 4. Customer Self-Cancel: Allowed only while Pending or Processing (restores stock atomically)
    @PutMapping("/{orderId}/cancel")
    public ResponseEntity<?> cancelOrder(@PathVariable Long orderId, Authentication authentication) {
        Optional<User> userOpt = getAuthenticatedUser(authentication);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Authentication required."));
        }

        Order cancelledOrder = orderService.cancelOrder(orderId, userOpt.get(), isAdmin(authentication));
        return ResponseEntity.ok(cancelledOrder);
    }
}
