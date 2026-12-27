package com.teckzun.ebusiness.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class DashboardStats {
    private BigDecimal totalSales;
    private long totalOrders;
    private long totalProducts;
    private long totalCustomers;

    public DashboardStats(BigDecimal totalSales, long totalOrders, long totalProducts, long totalCustomers) {
        this.totalSales = (totalSales != null) ? totalSales : BigDecimal.ZERO;
        this.totalOrders = totalOrders;
        this.totalProducts = totalProducts;
        this.totalCustomers = totalCustomers;
    }
}