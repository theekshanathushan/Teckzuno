package com.teckzun.ebusiness.service;

import com.teckzun.ebusiness.dto.OrderCreateRequest;
import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.model.OrderItem;
import com.teckzun.ebusiness.model.OrderStatus;
import com.teckzun.ebusiness.model.Product;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    public OrderService(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    public record OrderCreationResult(Order order, boolean duplicate) {}

    @Transactional
    public OrderCreationResult createOrder(OrderCreateRequest request, User currentUser, String rawIdempotencyKey) {
        String idempotencyKey = (rawIdempotencyKey != null && !rawIdempotencyKey.isBlank())
                ? rawIdempotencyKey.trim()
                : null;

        if (idempotencyKey != null) {
            if (idempotencyKey.length() > 100) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key must be at most 100 characters.");
            }
            Optional<Order> existing = orderRepository.findByIdempotencyKeyAndUserId(idempotencyKey, currentUser.getId());
            if (existing.isPresent()) {
                return new OrderCreationResult(existing.get(), true);
            }
        }

        Map<Long, Integer> mergedItems;
        try {
            mergedItems = request.resolveMergedItems();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }

        if (mergedItems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one product item is required to place an order.");
        }

        // Validate all products and stock before mutating anything
        List<Product> loadedProducts = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : mergedItems.entrySet()) {
            Long productId = entry.getKey();
            int qty = entry.getValue();

            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: " + productId));

            if (product.getPrice() == null || product.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product has an invalid price: " + product.getName());
            }

            if (product.getStockQuantity() < qty) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Insufficient stock for " + product.getName() + ". Available quantity: " + product.getStockQuantity()
                );
            }
            loadedProducts.add(product);
        }

        // Build authoritative order server-side
        Order newOrder = new Order();
        newOrder.setUserId(currentUser.getId());
        newOrder.setCustomerName(currentUser.getFullName() != null ? currentUser.getFullName() : request.getCustomerName());
        newOrder.setCustomerEmail(currentUser.getEmail());
        newOrder.setShippingAddress(request.getShippingAddress());
        newOrder.setShippingPhone(request.getShippingPhone() != null ? request.getShippingPhone() : currentUser.getPhoneNumber());
        newOrder.setPaymentMethod(
                request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank()
                        ? request.getPaymentMethod().trim().toUpperCase()
                        : "COD"
        );
        newOrder.setPaymentStatus("UNPAID");
        newOrder.setIdempotencyKey(idempotencyKey);
        newOrder.setStatus(OrderStatus.PROCESSING.getLabel());

        BigDecimal grandTotal = BigDecimal.ZERO;
        int totalUnits = 0;

        for (Product product : loadedProducts) {
            int qty = mergedItems.get(product.getId());
            product.setStockQuantity(product.getStockQuantity() - qty);
            product.setSoldQuantity(product.getSoldQuantity() + qty);
            productRepository.save(product);

            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(qty));
            grandTotal = grandTotal.add(lineTotal);
            totalUnits += qty;

            OrderItem item = new OrderItem();
            item.setProductId(product.getId());
            item.setProductName(product.getName());
            item.setProductImageUrl(product.getImageUrl());
            item.setQuantity(qty);
            item.setUnitPrice(product.getPrice());
            item.setLineTotal(lineTotal);
            newOrder.addItem(item);
        }

        // Populate backward-compatible summary columns on orders table
        Product primary = loadedProducts.get(0);
        newOrder.setProductId(primary.getId());
        newOrder.setProductImageUrl(primary.getImageUrl());
        newOrder.setProductName(
                loadedProducts.size() == 1
                        ? primary.getName()
                        : primary.getName() + " (+" + (loadedProducts.size() - 1) + " more)"
        );
        newOrder.setQuantity(totalUnits);
        newOrder.setTotalAmount(grandTotal);

        Order savedOrder = orderRepository.save(newOrder);
        return new OrderCreationResult(savedOrder, false);
    }

    @Transactional
    public Order updateStatusByAdmin(Long orderId, String requestedStatus) {
        OrderStatus targetStatus = OrderStatus.fromLabel(requestedStatus)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid status. Allowed values: Pending, Processing, Shipped, Delivered, Completed, Cancelled"
                ));

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));

        OrderStatus currentStatus = OrderStatus.fromLabel(order.getStatus()).orElse(OrderStatus.PROCESSING);

        if (!currentStatus.canTransitionTo(targetStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid status transition from " + currentStatus.getLabel() + " to " + targetStatus.getLabel() + "."
            );
        }

        if (targetStatus == OrderStatus.CANCELLED && currentStatus != OrderStatus.CANCELLED) {
            restoreStockForOrder(order);
            if ("PAID".equalsIgnoreCase(order.getPaymentStatus())) {
                order.setPaymentStatus("REFUND_PENDING");
            }
        }

        order.setStatus(targetStatus.getLabel());
        return orderRepository.save(order);
    }

    @Transactional
    public Order cancelOrder(Long orderId, User currentUser, boolean isAdmin) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));

        if (!isAdmin && !currentUser.getId().equals(order.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: you can only cancel your own orders.");
        }

        OrderStatus currentStatus = OrderStatus.fromLabel(order.getStatus()).orElse(OrderStatus.PROCESSING);
        if (!currentStatus.isCancellableByCustomer()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Order in status '" + currentStatus.getLabel() + "' cannot be cancelled."
            );
        }

        restoreStockForOrder(order);
        if ("PAID".equalsIgnoreCase(order.getPaymentStatus())) {
            order.setPaymentStatus("REFUND_PENDING");
        }
        order.setStatus(OrderStatus.CANCELLED.getLabel());
        return orderRepository.save(order);
    }

    @Transactional
    public Order completeOrder(Long orderId, User currentUser, boolean isAdmin) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));

        if (!isAdmin && !currentUser.getId().equals(order.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: you can only update your own orders.");
        }

        OrderStatus currentStatus = OrderStatus.fromLabel(order.getStatus()).orElse(OrderStatus.PROCESSING);
        if (currentStatus == OrderStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot complete a cancelled order.");
        }

        if (isAdmin) {
            if (!currentStatus.canTransitionTo(OrderStatus.COMPLETED)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Order must be Shipped or Delivered before marking Completed (current: " + currentStatus.getLabel() + ")."
                );
            }
        } else {
            if (currentStatus != OrderStatus.DELIVERED && currentStatus != OrderStatus.COMPLETED) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "You can only confirm completion after the order has been Delivered."
                );
            }
        }

        order.setStatus(OrderStatus.COMPLETED.getLabel());
        return orderRepository.save(order);
    }

    private void restoreStockForOrder(Order order) {
        if (order.getItems() != null && !order.getItems().isEmpty()) {
            for (OrderItem item : order.getItems()) {
                if (item.getProductId() != null) {
                    int qty = (item.getQuantity() != null && item.getQuantity() > 0) ? item.getQuantity() : 1;
                    productRepository.findById(item.getProductId()).ifPresent(product -> {
                        product.setStockQuantity(product.getStockQuantity() + qty);
                        product.setSoldQuantity(Math.max(0, product.getSoldQuantity() - qty));
                        productRepository.save(product);
                    });
                }
            }
        } else if (order.getProductId() != null) {
            // Legacy single-item order rows created before OrderItem existed
            int qty = (order.getQuantity() != null && order.getQuantity() > 0) ? order.getQuantity() : 1;
            productRepository.findById(order.getProductId()).ifPresent(product -> {
                product.setStockQuantity(product.getStockQuantity() + qty);
                product.setSoldQuantity(Math.max(0, product.getSoldQuantity() - qty));
                productRepository.save(product);
            });
        }
    }
}
