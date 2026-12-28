package com.teckzun.ebusiness.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Supports both legacy single-item checkout payloads ({productId, quantity})
 * and modern multi-item cart checkout payloads ({items: [{productId, quantity}, ...]}).
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderCreateRequest {

    // Legacy single-item fields
    private Long productId;
    private Integer quantity;

    // Multi-item cart field
    @Valid
    private List<ItemRequest> items;

    // Optional customer/shipping/payment metadata (server never trusts price, status, or userId)
    @Size(max = 100)
    private String customerName;

    @Size(max = 500, message = "Shipping address must be at most 500 characters")
    private String shippingAddress;

    @Size(max = 30, message = "Shipping phone must be at most 30 characters")
    private String shippingPhone;

    @Size(max = 30, message = "Payment method must be at most 30 characters")
    private String paymentMethod;

    @Data
    public static class ItemRequest {
        @NotNull(message = "Product ID is required")
        private Long productId;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Order quantity must be at least 1")
        private Integer quantity;
    }

    /**
     * Normalizes either single-item or multi-item input into merged (productId -> quantity) pairs.
     */
    public Map<Long, Integer> resolveMergedItems() {
        Map<Long, Integer> merged = new LinkedHashMap<>();
        if (items != null && !items.isEmpty()) {
            for (ItemRequest item : items) {
                if (item.getProductId() == null) {
                    throw new IllegalArgumentException("Product ID is required for every order item.");
                }
                int qty = item.getQuantity() != null ? item.getQuantity() : 0;
                if (qty <= 0) {
                    throw new IllegalArgumentException("Order quantity must be at least 1.");
                }
                merged.merge(item.getProductId(), qty, Integer::sum);
            }
        } else if (productId != null) {
            int qty = (quantity != null) ? quantity : 1;
            if (qty <= 0) {
                throw new IllegalArgumentException("Order quantity must be at least 1.");
            }
            merged.put(productId, qty);
        }
        return merged;
    }

    public List<Long> requestedProductIds() {
        return new ArrayList<>(resolveMergedItems().keySet());
    }
}
