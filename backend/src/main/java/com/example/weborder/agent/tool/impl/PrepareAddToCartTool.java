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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * MEDIUM risk: never mutates the cart — validates and mints a one-time
 * ACTION_CONFIRM token. Accepts one product or a list; the confirm card lets
 * the user tick/untick products before confirming, and CartService.add runs
 * only for the final selection after the user clicks (and after a second
 * safety review of that selection).
 */
@Component
@RequiredArgsConstructor
public class PrepareAddToCartTool implements AgentTool {

    private static final int MAX_ITEMS = 6;

    private final ToolSupport support;
    private final ProductMapper productMapper;
    private final ActionTokenService actionTokens;

    @Override
    public String name() {
        return "prepare_add_to_cart";
    }

    @Override
    public String description() {
        return "Prepare adding one or more products to the cart. Returns a "
                + "confirmation request where the user can tick/untick each product "
                + "and must approve; nothing is added yet.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        support.prop(schema, "productId", "integer",
                "single product id from an earlier tool result (use items for several)");
        ObjectNode quantity = support.prop(schema, "quantity", "integer",
                "quantity for productId, default 1");
        quantity.put("minimum", 1);
        quantity.put("maximum", 99);
        ObjectNode items = support.prop(schema, "items", "array",
                "several products to propose at once; the user selects via checkboxes");
        ObjectNode item = support.getMapper().createObjectNode();
        item.put("type", "object");
        ObjectNode props = item.putObject("properties");
        props.putObject("productId").put("type", "integer");
        ObjectNode qty = props.putObject("quantity");
        qty.put("type", "integer");
        qty.put("minimum", 1);
        qty.put("maximum", 99);
        item.putArray("required").add("productId");
        items.set("items", item);
        items.put("maxItems", MAX_ITEMS);
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.MEDIUM;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        // productId -> quantity, in request order; single + list forms merge
        Map<Long, Integer> wanted = new LinkedHashMap<>();
        if (args.hasNonNull("productId")) {
            wanted.put(args.get("productId").asLong(),
                    args.hasNonNull("quantity") ? args.get("quantity").asInt() : 1);
        }
        for (JsonNode n : args.path("items")) {
            if (n.hasNonNull("productId")) {
                wanted.merge(n.get("productId").asLong(),
                        n.hasNonNull("quantity") ? n.get("quantity").asInt() : 1, Integer::sum);
            }
        }
        if (wanted.isEmpty()) {
            throw new ToolException(AgentErrorType.INVALID_TOOL_ARGS,
                    "provide productId or a non-empty items array");
        }
        if (wanted.size() > MAX_ITEMS) {
            throw new ToolException(AgentErrorType.INVALID_TOOL_ARGS,
                    "at most " + MAX_ITEMS + " products per confirmation");
        }

        ObjectNode result = support.getMapper().createObjectNode();
        result.put("type", "ACTION_CONFIRM");
        result.put("action", "ADD_TO_CART");
        ArrayNode itemArr = result.putArray("items");
        ObjectNode payload = support.getMapper().createObjectNode();
        ArrayNode payloadItems = payload.putArray("items");
        for (Map.Entry<Long, Integer> entry : wanted.entrySet()) {
            Product product = productMapper.selectById(entry.getKey());
            if (product == null || product.getStatus() != ProductStatus.ON_SALE) {
                throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                        "product " + entry.getKey() + " not found or not on sale");
            }
            if (entry.getValue() > product.getStock()) {
                throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                        "insufficient stock for " + product.getName()
                                + " (available " + product.getStock() + ")");
            }
            ObjectNode line = support.brief(product);
            line.put("image", product.getImage());
            line.put("quantity", entry.getValue());
            line.put("selected", true);
            itemArr.add(line);
            ObjectNode p = payloadItems.addObject();
            p.put("productId", entry.getKey());
            p.put("quantity", entry.getValue());
        }
        ActionTokenService.PendingAction pending = actionTokens.mint(
                ctx.getUserId(), ctx.getSessionId(), "ADD_TO_CART", payload.toString());
        result.put("token", pending.token());
        result.put("expiresInSeconds", ActionTokenService.TTL_SECONDS);
        return result;
    }
}
