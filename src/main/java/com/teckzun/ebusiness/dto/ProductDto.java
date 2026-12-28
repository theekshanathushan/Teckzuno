package com.teckzun.ebusiness.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class ProductDto {
    @NotBlank(message = "Product name is required")
    @Size(max = 255, message = "Product name must be at most 255 characters")
    private String name;

    @Size(max = 1000, message = "Description must be at most 1000 characters")
    private String description;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.01", message = "Price must be greater than 0")
    private BigDecimal price;

    @NotNull(message = "Stock quantity is required")
    @Min(value = 0, message = "Stock quantity cannot be negative")
    private Integer stockQuantity = 0;

    @Size(max = 100, message = "Category must be at most 100 characters")
    private String category;

    private String imageUrl;
    private String image2Url;
    private String image3Url;
    private String image4Url;

    @Size(max = 2000, message = "Key features must be at most 2000 characters")
    private String keyFeatures;

    @Size(max = 2000, message = "Specifications must be at most 2000 characters")
    private String specifications;
}