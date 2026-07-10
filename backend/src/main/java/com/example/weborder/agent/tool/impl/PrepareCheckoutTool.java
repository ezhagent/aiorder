package com.example.weborder.agent.tool.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.runtime.ActionTokenService;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.agent.tool.ToolException;
import com.example.weborder.entity.Address;
import com.example.weborder.entity.Product;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.mapper.AddressMapper;
import com.example.weborder.mapper.ProductMapper;
import com.example.weborder.service.CartService;
import com.example.weborder.vo.CartItemVO;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * HIGH risk: prepares a checkout preview from DB-fresh prices/stock and the
 * default address, and mints a one-time token. Order creation runs only after
 * the user confirms the preview (see AgentActionService).
 */
@Component
@RequiredArgsConstructor
public class PrepareCheckoutTool implements AgentTool {

    private final ToolSupport support;
    private final ProductMapper productMapper;
    private final AddressMapper addressMapper;
    private final CartService cartService;
    private final ActionTokenService actionTokens;

    @Override
    public String name() {
        return "prepare_checkout";
    }

    @Override
    public String description() {
        return "Prepare a checkout preview. Omit items to use the user's selected "
                + "cart items. Returns real prices, stock, address and a confirmation "
                + "token; no order is created yet.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        ObjectNode items = support.prop(schema, "items", "array",
                "products to buy directly; omit to check out the selected cart items");
        ObjectNode item = support.getMapper().createObjectNode();
        item.put("type", "object");
        ObjectNode props = item.putObject("properties");
        ObjectNode pid = props.putObject("productId");
        pid.put("type", "integer");
        ObjectNode qty = props.putObject("quantity");
        qty.put("type", "integer");
        qty.put("minimum", 1);
        qty.put("maximum", 99);
        item.putArray("required").add("productId");
        items.set("items", item);
        items.put("maxItems", 20);
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.HIGH;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        // productId -> quantity, in request order
        Map<Long, Integer> wanted = new LinkedHashMap<>();
        boolean fromCart = !args.has("items") || args.get("items").isEmpty();
        if (fromCart) {
            for (CartItemVO item : cartService.list(ctx.getUserId())) {
                if (item.getSelected() == 1 && item.getProductStatus() == 1) {
                    wanted.put(item.getProductId(), item.getQuantity());
                }
            }
            if (wanted.isEmpty()) {
                throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                        "no selected items in the cart");
            }
        } else {
            args.get("items").forEach(n -> wanted.merge(n.get("productId").asLong(),
                    n.hasNonNull("quantity") ? n.get("quantity").asInt() : 1, Integer::sum));
        }

        BigDecimal total = BigDecimal.ZERO;
        List<ObjectNode> lines = new ArrayList<>();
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
            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(entry.getValue()));
            total = total.add(subtotal);
            ObjectNode line = support.brief(product);
            line.put("quantity", entry.getValue());
            line.put("subtotal", subtotal.doubleValue());
            line.put("selected", true); // user can untick lines on the preview card
            lines.add(line);
        }

        Address address = defaultAddress(ctx.getUserId());
        ObjectNode result = support.getMapper().createObjectNode();
        result.put("type", "CHECKOUT_PREVIEW");
        result.put("action", "CREATE_ORDER");
        ArrayNode itemArr = result.putArray("items");
        lines.forEach(itemArr::add);
        result.put("totalAmount", total.doubleValue());
        if (address == null) {
            // no token without a shipping address; UI guides the user to add one
            result.put("addressMissing", true);
            return result;
        }
        ObjectNode addr = result.putObject("address");
        addr.put("addressId", address.getId());
        addr.put("receiver", address.getReceiver());
        addr.put("phone", address.getPhone());
        addr.put("fullAddress", address.getProvince() + " " + address.getCity() + " "
                + address.getDistrict() + " " + address.getDetailAddress());
        // all of the user's addresses so the confirm card can offer a choice
        // (confirm accepts an addressId override; ownership re-checked there)
        ArrayNode addressArr = result.putArray("addresses");
        for (Address a : addressMapper.selectList(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, ctx.getUserId())
                .orderByDesc(Address::getIsDefault)
                .orderByAsc(Address::getId)
                .last("LIMIT 6"))) {
            ObjectNode entry = addressArr.addObject();
            entry.put("addressId", a.getId());
            entry.put("receiver", a.getReceiver());
            entry.put("phone", a.getPhone());
            entry.put("fullAddress", a.getProvince() + " " + a.getCity() + " "
                    + a.getDistrict() + " " + a.getDetailAddress());
            entry.put("isDefault", Integer.valueOf(1).equals(a.getIsDefault()));
        }

        ObjectNode payload = support.getMapper().createObjectNode();
        payload.put("fromCart", fromCart);
        payload.put("addressId", address.getId());
        ArrayNode payloadItems = payload.putArray("items");
        wanted.forEach((productId, quantity) -> {
            ObjectNode n = payloadItems.addObject();
            n.put("productId", productId);
            n.put("quantity", quantity);
        });
        ActionTokenService.PendingAction pending = actionTokens.mint(
                ctx.getUserId(), ctx.getSessionId(), "CREATE_ORDER", payload.toString());
        result.put("token", pending.token());
        result.put("expiresInSeconds", ActionTokenService.TTL_SECONDS);
        return result;
    }

    private Address defaultAddress(Long userId) {
        Address address = addressMapper.selectOne(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, userId)
                .eq(Address::getIsDefault, 1)
                .last("LIMIT 1"));
        if (address != null) {
            return address;
        }
        return addressMapper.selectOne(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, userId)
                .orderByDesc(Address::getId)
                .last("LIMIT 1"));
    }
}
