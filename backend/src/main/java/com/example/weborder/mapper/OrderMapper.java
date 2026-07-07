package com.example.weborder.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.weborder.entity.Order;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Select;

public interface OrderMapper extends BaseMapper<Order> {

    /** Total sales amount of all paid orders (paid, shipped or completed). */
    @Select("SELECT IFNULL(SUM(total_amount), 0) FROM orders "
            + "WHERE status IN ('PENDING_SHIPMENT', 'SHIPPED', 'COMPLETED')")
    BigDecimal sumSalesAmount();

    @Select("SELECT status, COUNT(*) AS count FROM orders GROUP BY status")
    List<Map<String, Object>> countByStatus();
}
