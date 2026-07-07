package com.example.weborder.agent.tool.impl;

import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.runtime.ActionTokenService;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.agent.tool.ToolException;
import com.example.weborder.entity.Product;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.mapper.ProductMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * MEDIUM risk: never mutates the cart — validates and mints a one-time
 * ACTION_CONFIRM token; CartService.add runs only after the user clicks.
 */
@Component
@RequiredArgsConstructor
public class PrepareAddToCartTool implements AgentTool {

    private final ToolSupport support;
    private final ProductMapper productMapper;
    private final ActionTokenService actionTokens;

    @Override
    public String name() {
        return "prepare_add_to_cart";
    }

    @Override
    public String description() {
        return "Prepare adding a product to the cart. Returns a confirmation "
                + "request the user must approve; nothing is added yet.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        support.prop(schema, "productId", "integer", "id from an earlier tool result");
        ObjectNode quantity = support.prop(schema, "quantity", "integer", "default 1");
        quantity.put("minimum", 1);
        quantity.put("maximum", 99);
        support.required(schema, "productId");
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.MEDIUM;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        long productId = args.get("productId").asLong();
        int quantity = args.hasNonNull("quantity") ? args.get("quantity").asInt() : 1;
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() != ProductStatus.ON_SALE) {
            throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                    "product " + productId + " not found or not on sale");
        }
        if (quantity > product.getStock()) {
            throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                    "insufficient stock for " + product.getName()
                            + " (available " + product.getStock() + ")");
        }
        ObjectNode payload = support.getMapper().createObjectNode();
        payload.put("productId", productId);
        payload.put("quantity", quantity);
        ActionTokenService.PendingAction pending = actionTokens.mint(
                ctx.getUserId(), ctx.getSessionId(), "ADD_TO_CART", payload.toString());

        ObjectNode result = support.getMapper().createObjectNode();
        result.put("type", "ACTION_CONFIRM");
        result.put("action", "ADD_TO_CART");
        result.put("token", pending.token());
        result.set("product", support.brief(product));
        result.put("quantity", quantity);
        result.put("expiresInSeconds", ActionTokenService.TTL_SECONDS);
        return result;
    }
}
