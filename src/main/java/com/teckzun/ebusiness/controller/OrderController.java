package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.model.Product;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.ProductRepository;
import com.teckzun.ebusiness.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public OrderController(OrderRepository orderRepository,
                           ProductRepository productRepository,
                           UserRepository userRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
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

    // 1. Process Checkout: Save a new order to the database AND update stock atomically
    @PostMapping
    @Transactional
    public ResponseEntity<?> createOrder(@RequestBody Order orderRequest, Authentication authentication) {
        Optional<User> userOpt = getAuthenticatedUser(authentication);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Authentication required to place an order."));
        }
        User currentUser = userOpt.get();

        if (orderRequest.getProductId() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Product ID is required to place an order."));
        }

        Optional<Product> productOpt = productRepository.findById(orderRequest.getProductId());
        if (productOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Product not found."));
        }

        Product product = productOpt.get();

        int orderedQty = (orderRequest.getQuantity() != null) ? orderRequest.getQuantity() : 1;
        if (orderedQty <= 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Order quantity must be at least 1."));
        }

        if (product.getStockQuantity() < orderedQty) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "Insufficient stock. Available quantity: " + product.getStockQuantity()));
        }

        // Deduct exact ordered quantity from stock and increment sold count
        product.setStockQuantity(product.getStockQuantity() - orderedQty);
        product.setSoldQuantity(product.getSoldQuantity() + orderedQty);
        productRepository.save(product);

        // Build authoritative order server-side (never trust client price, status, or userId)
        Order newOrder = new Order();
        newOrder.setUserId(currentUser.getId());
        newOrder.setCustomerName(currentUser.getFullName() != null ? currentUser.getFullName() : orderRequest.getCustomerName());
        newOrder.setCustomerEmail(currentUser.getEmail());
        newOrder.setProductId(product.getId());
        newOrder.setProductName(product.getName());
        newOrder.setProductImageUrl(product.getImageUrl());
        newOrder.setQuantity(orderedQty);
        newOrder.setTotalAmount(product.getPrice().multiply(BigDecimal.valueOf(orderedQty)));
        newOrder.setStatus("Processing");

        Order savedOrder = orderRepository.save(newOrder);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedOrder);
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

    // 3. Complete Order: Allow order owner or ADMIN to mark an order as completed
    @PutMapping("/{orderId}/complete")
    public ResponseEntity<?> completeOrder(@PathVariable Long orderId, Authentication authentication) {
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
                    .body(Map.of("message", "Access denied: you can only update your own orders."));
        }

        if ("Cancelled".equalsIgnoreCase(order.getStatus())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Cannot complete a cancelled order."));
        }

        order.setStatus("Completed");
        Order updatedOrder = orderRepository.save(order);
        return ResponseEntity.ok(updatedOrder);
    }
}
