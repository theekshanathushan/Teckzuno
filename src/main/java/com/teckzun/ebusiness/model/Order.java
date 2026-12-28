package com.teckzun.ebusiness.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;          // NEW: Links order to the specific user
    private Long productId;       // NEW: Links to the specific product bought

    private String productName;     // NEW: To display on My Orders page

    @Column(columnDefinition = "LONGTEXT")
    private String productImageUrl; // NEW: To display the picture on My Orders page

    private String customerName;
    private String customerEmail;

    private Integer quantity; // How many units of this product were ordered

    private BigDecimal totalAmount;

    private String status; // e.g., "Pending", "Processing", "Shipped", "Delivered"

    private LocalDateTime orderDate;

    @PrePersist
    protected void onCreate() {
        this.orderDate = LocalDateTime.now();
    }
}