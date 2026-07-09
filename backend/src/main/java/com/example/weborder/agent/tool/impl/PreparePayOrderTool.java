package com.example.weborder.agent.tool.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.runtime.ActionTokenService;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.agent.tool.ToolException;
import com.example.weborder.entity.Order;
import com.example.weborder.enums.OrderStatus;
import com.example.weborder.mapper.OrderMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * HIGH risk: never pays — validates the (own, unpaid) order and mints a
 * one-time PAY_ORDER token; OrderService.pay runs only after the user
 * confirms the payment card (and after the confirm-time safety review).
 */
@Component
@RequiredArgsConstructor
public class PreparePayOrderTool implements AgentTool {

    private final ToolSupport support;
    private final OrderMapper orderMapper;
    private final ActionTokenService actionTokens;

    @Override
    public String name() {
        return "prepare_pay_order";
    }

    @Override
    public String description() {
        return "Prepare the (simulated) payment of an unpaid order. Omit orderId "
                + "to pay the user's most recent unpaid order. Returns a payment "
                + "confirmation the user must approve; nothing is paid yet.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        support.prop(schema, "orderId", "integer",
                "an unpaid order of this user; omit for the latest unpaid order");
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.HIGH;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        Order order;
        if (args.hasNonNull("orderId")) {
            order = orderMapper.selectById(args.get("orderId").asLong());
            // same message for foreign and missing orders: no existence leak
            if (order == null || !order.getUserId().equals(ctx.getUserId())
                    || order.getStatus() != OrderStatus.PENDING_PAYMENT) {
                throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                        "no payable order with id " + args.get("orderId").asLong());
            }
        } else {
            order = orderMapper.selectOne(new LambdaQueryWrapper<Order>()
                    .eq(Order::getUserId, ctx.getUserId())
                    .eq(Order::getStatus, OrderStatus.PENDING_PAYMENT)
                    .orderByDesc(Order::getId)
                    .last("LIMIT 1"));
            if (order == null) {
                throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                        "the user has no unpaid orders");
            }
        }

        ObjectNode payload = support.getMapper().createObjectNode();
        payload.put("orderId", order.getId());
        ActionTokenService.PendingAction pending = actionTokens.mint(
                ctx.getUserId(), ctx.getSessionId(), "PAY_ORDER", payload.toString());

        ObjectNode result = support.getMapper().createObjectNode();
        result.put("type", "PAYMENT_CONFIRM");
        result.put("action", "PAY_ORDER");
        result.put("token", pending.token());
        result.put("orderId", order.getId());
        result.put("orderNo", order.getOrderNo());
        result.put("totalAmount", order.getTotalAmount().doubleValue());
        result.put("expiresInSeconds", ActionTokenService.TTL_SECONDS);
        return result;
    }
}
