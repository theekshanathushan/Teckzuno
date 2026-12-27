package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.model.Product;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository; // Inject ProductRepository

    // Update the constructor to include ProductRepository
    public OrderController(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    // 1. Process Checkout: Save a new order to the database AND update stock
    @PostMapping
    public ResponseEntity<?> createOrder(@RequestBody Order order) {

        // Ensure a product ID was passed in the order
        if (order.getProductId() == null) {
            return ResponseEntity.badRequest().body("Product ID is required to place an order.");
        }

        // Fetch the specific product from the database
        Optional<Product> productOpt = productRepository.findById(order.getProductId());

        if (productOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Product not found.");
        }

        Product product = productOpt.get();

        // Determine the quantity being ordered (default to 1 if not provided)
        int orderedQty = (order.getQuantity() != null && order.getQuantity() > 0) ? order.getQuantity() : 1;

        // Check if there is enough stock before placing the order
        if (product.getStockQuantity() <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Sorry, this product is out of stock!");
        }

        // Deduct the ordered quantity from stock (min 0) and add to sold quantity
        product.setStockQuantity(Math.max(0, product.getStockQuantity() - orderedQty));
        product.setSoldQuantity(product.getSoldQuantity() + orderedQty);

        // Save the updated product stock back to the database
        productRepository.save(product);

        // Set default order status
        if (order.getStatus() == null) {
            order.setStatus("Processing");
        }

        // Save the new order
        Order savedOrder = orderRepository.save(order);

        return ResponseEntity.ok(savedOrder);
    }

    // 2. My Orders Page: Get all orders belonging to a specific user
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Order>> getUserOrders(@PathVariable Long userId) {
        List<Order> userOrders = orderRepository.findByUserId(userId);
        return ResponseEntity.ok(userOrders);
    }

    // 2.5 Order Details Page: Get a specific order by its ID
    @GetMapping("/{orderId}")
    public ResponseEntity<?> getOrderById(@PathVariable Long orderId) {
        Optional<Order> orderOpt = orderRepository.findById(orderId);
        if (orderOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Order not found.");
        }
        return ResponseEntity.ok(orderOpt.get());
    }

    // 3. Complete Order: Allow users to mark an order as completed
    @PutMapping("/{orderId}/complete")
    public ResponseEntity<?> completeOrder(@PathVariable Long orderId) {
        Optional<Order> orderOpt = orderRepository.findById(orderId);
        if (orderOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Order not found.");
        }

        Order order = orderOpt.get();
        order.setStatus("Completed");
        Order updatedOrder = orderRepository.save(order);

        return ResponseEntity.ok(updatedOrder);
    }
}