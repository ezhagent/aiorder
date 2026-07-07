package com.example.weborder.agent.tool.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.entity.Order;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.OrderMapper;
import com.example.weborder.service.OrderService;
import com.example.weborder.vo.OrderVO;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * LOW risk: status of one of the user's own orders. Foreign or unknown orders
 * both answer found=false — no existence leak across users.
 */
@Component
@RequiredArgsConstructor
public class GetOrderStatusTool implements AgentTool {

    private final ToolSupport support;
    private final OrderService orderService;
    private final OrderMapper orderMapper;
    private final GetMyOrdersTool getMyOrdersTool;

    @Override
    public String name() {
        return "get_order_status";
    }

    @Override
    public String description() {
        return "Get one order of the current user by orderId or orderNo.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        support.prop(schema, "orderId", "integer", "numeric order id");
        support.prop(schema, "orderNo", "string", "order number string");
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.LOW;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        Long orderId = args.hasNonNull("orderId") ? args.get("orderId").asLong() : null;
        String orderNo = args.path("orderNo").asText(null);
        if (orderId == null && StringUtils.hasText(orderNo)) {
            Order order = orderMapper.selectOne(new LambdaQueryWrapper<Order>()
                    .eq(Order::getUserId, ctx.getUserId())
                    .eq(Order::getOrderNo, orderNo)
                    .last("LIMIT 1"));
            orderId = order == null ? null : order.getId();
        }
        ObjectNode result = support.getMapper().createObjectNode();
        if (orderId == null) {
            result.put("found", false);
            return result;
        }
        try {
            OrderVO vo = orderService.detail(ctx.getUserId(), orderId);
            result.put("found", true);
            result.set("order", getMyOrdersTool.orderBrief(vo));
        } catch (BusinessException e) {
            result.put("found", false);
        }
        return result;
    }
}
