package com.teckzun.ebusiness.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;          // Links order to the specific user
    private Long productId;       // Primary product ID (backward compatibility for single-item UI)

    private String productName;   // Primary product summary for My Orders display

    @Column(columnDefinition = "LONGTEXT")
    private String productImageUrl;

    private String customerName;
    private String customerEmail;

    @Column(length = 500)
    private String shippingAddress;

    @Column(length = 30)
    private String shippingPhone;

    @Column(length = 30)
    private String paymentMethod = "COD";

    @Column(length = 30)
    private String paymentStatus = "UNPAID";

    @Column(unique = true, length = 100)
    private String idempotencyKey;

    private Integer quantity; // Total units across items (or single-item quantity)

    @Column(precision = 19, scale = 2)
    private BigDecimal totalAmount;

    private String status; // "Pending", "Processing", "Shipped", "Delivered", "Completed", "Cancelled"

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<OrderItem> items = new ArrayList<>();

    private LocalDateTime orderDate;

    public void addItem(OrderItem item) {
        item.setOrder(this);
        this.items.add(item);
    }

    @PrePersist
    protected void onCreate() {
        this.orderDate = LocalDateTime.now();
        if (this.paymentMethod == null || this.paymentMethod.isBlank()) {
            this.paymentMethod = "COD";
        }
        if (this.paymentStatus == null || this.paymentStatus.isBlank()) {
            this.paymentStatus = "UNPAID";
        }
    }
}