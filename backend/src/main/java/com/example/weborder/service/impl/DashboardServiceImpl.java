package com.example.weborder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.entity.Product;
import com.example.weborder.mapper.OrderMapper;
import com.example.weborder.mapper.ProductMapper;
import com.example.weborder.mapper.UserMapper;
import com.example.weborder.service.DashboardService;
import com.example.weborder.vo.DashboardVO;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final UserMapper userMapper;
    private final ProductMapper productMapper;
    private final OrderMapper orderMapper;

    @Override
    public DashboardVO statistics() {
        DashboardVO vo = new DashboardVO();
        vo.setTotalUsers(userMapper.selectCount(null));
        vo.setTotalProducts(productMapper.selectCount(null));
        vo.setTotalOrders(orderMapper.selectCount(null));
        vo.setTotalSales(orderMapper.sumSalesAmount());

        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (Map<String, Object> row : orderMapper.countByStatus()) {
            statusCounts.put(String.valueOf(row.get("status")),
                    ((Number) row.get("count")).longValue());
        }
        vo.setOrderStatusCounts(statusCounts);

        List<Map<String, Object>> top = productMapper.selectList(new LambdaQueryWrapper<Product>()
                        .orderByDesc(Product::getSales)
                        .last("LIMIT 5"))
                .stream()
                .map(p -> Map.<String, Object>of("name", p.getName(), "sales", p.getSales()))
                .toList();
        vo.setTopProducts(top);
        return vo;
    }
}
