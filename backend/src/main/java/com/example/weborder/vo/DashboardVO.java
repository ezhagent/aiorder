package com.example.weborder.vo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;

@Data
public class DashboardVO {

    private Long totalUsers;
    private Long totalProducts;
    private Long totalOrders;
    private BigDecimal totalSales;
    /** order status -> order count */
    private Map<String, Long> orderStatusCounts;
    /** best sellers: [{name, sales}] */
    private List<Map<String, Object>> topProducts;
}
