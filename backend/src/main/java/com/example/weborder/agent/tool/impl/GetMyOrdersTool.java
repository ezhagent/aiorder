package com.example.weborder.agent.tool.impl;

import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.agent.tool.ToolException;
import com.example.weborder.entity.OrderItem;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.service.OrderService;
import com.example.weborder.vo.OrderVO;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** LOW risk: the run user's own orders (ownership by construction). */
@Component
@RequiredArgsConstructor
public class GetMyOrdersTool implements AgentTool {

    private final ToolSupport support;
    private final OrderService orderService;

    @Override
    public String name() {
        return "get_my_orders";
    }

    @Override
    public String description() {
        return "List the current user's recent orders, optionally filtered by status "
                + "(PENDING_PAYMENT / PENDING_SHIPMENT / SHIPPED / COMPLETED / CANCELLED).";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        ObjectNode status = support.prop(schema, "status", "string", "order status filter");
        status.putArray("enum").add("PENDING_PAYMENT").add("PENDING_SHIPMENT")
                .add("SHIPPED").add("COMPLETED").add("CANCELLED");
        ObjectNode limit = support.prop(schema, "limit", "integer", "max orders, default 5");
        limit.put("minimum", 1);
        limit.put("maximum", 10);
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.LOW;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        int limit = args.hasNonNull("limit") ? args.get("limit").asInt() : 5;
        String status = args.path("status").asText(null);
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<OrderVO> page;
        try {
            page = orderService.page(ctx.getUserId(), 1, limit, status);
        } catch (BusinessException e) {
            throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR, e.getMessage(), e);
        }
        ObjectNode result = support.getMapper().createObjectNode();
        ArrayNode orders = result.putArray("orders");
        for (OrderVO vo : page.getRecords()) {
            orders.add(orderBrief(vo));
        }
        result.put("total", page.getTotal());
        return result;
    }

    ObjectNode orderBrief(OrderVO vo) {
        ObjectNode node = support.getMapper().createObjectNode();
        node.put("orderId", vo.getId());
        node.put("orderNo", vo.getOrderNo());
        node.put("status", vo.getStatus().name());
        node.put("totalAmount", vo.getTotalAmount().doubleValue());
        node.put("createTime", String.valueOf(vo.getCreateTime()));
        ArrayNode items = node.putArray("items");
        for (OrderItem item : vo.getItems()) {
            ObjectNode i = items.addObject();
            i.put("productId", item.getProductId());
            i.put("productName", item.getProductName());
            i.put("quantity", item.getQuantity());
            i.put("price", item.getProductPrice().doubleValue());
        }
        return node;
    }
}
