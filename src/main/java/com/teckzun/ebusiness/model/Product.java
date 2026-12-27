package com.teckzun.ebusiness.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;

@Entity
@Data
@Table(name = "products") // Good practice to explicitly name the table
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // NEW: Prevents race conditions if two customers buy the exact same item at the same time
    @Version
    private Long version;

    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private BigDecimal price;

    // Essential for the new dynamic stock update feature
    @Column(nullable = false)
    private int stockQuantity;

    // Essential for the admin dashboard analytics
    @Column(nullable = false, columnDefinition = "integer default 0")
    private int soldQuantity = 0;

    private String category;

    // Main Image
    @Column(columnDefinition = "LONGTEXT")
    private String imageUrl;

    // Additional Images
    @Column(columnDefinition = "LONGTEXT")
    private String image2Url;
    
    @Column(columnDefinition = "LONGTEXT")
    private String image3Url;
    
    @Column(columnDefinition = "LONGTEXT")
    private String image4Url;

    @Column(length = 2000)
    private String keyFeatures;

    @Column(length = 2000)
    private String specifications;
}