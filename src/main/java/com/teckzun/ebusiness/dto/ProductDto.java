package com.teckzun.ebusiness.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ProductDto {
    private String name;
    private String description;
    private BigDecimal price;
    private Integer stockQuantity;
    private String category;

    private String imageUrl;
    private String image2Url;
    private String image3Url;
    private String image4Url;

    private String keyFeatures;
    private String specifications;
}