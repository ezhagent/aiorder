package com.example.weborder.agent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.weborder.agent.runtime.ActionTokenService;
import com.example.weborder.agent.service.AgentActionService;
import com.example.weborder.dto.CartAddDTO;
import com.example.weborder.entity.Cart;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.CartMapper;
import com.example.weborder.service.CartService;
import com.example.weborder.service.OrderService;
import com.example.weborder.vo.OrderVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only place agent-prepared actions become real mutations — and it still
 * goes through CartService/OrderService, which re-validate everything
 * (ownership, stock, price, status transitions).
 */
@Service
@RequiredArgsConstructor
public class AgentActionServiceImpl implements AgentActionService {

    private final ActionTokenService actionTokens;
    private final CartService cartService;
    private final OrderService orderService;
    private final CartMapper cartMapper;
    private final ObjectMapper mapper;

    @Override
    @Transactional
    public Map<String, Object> confirm(Long userId, String token) {
        ActionTokenService.PendingAction pending = actionTokens.consume(token, userId);
        JsonNode payload;
        try {
            payload = mapper.readTree(pending.payloadJson());
        } catch (Exception e) {
            throw new BusinessException("error.agent.action.notfound");
        }
        return switch (pending.action()) {
            case "ADD_TO_CART" -> {
                CartAddDTO dto = new CartAddDTO();
                dto.setProductId(payload.get("productId").asLong());
                dto.setQuantity(payload.get("quantity").asInt());
                cartService.add(userId, dto);
                yield Map.of("action", "ADD_TO_CART", "productId", dto.getProductId(),
                        "quantity", dto.getQuantity());
            }
            case "CREATE_ORDER" -> {
                if (!payload.path("fromCart").asBoolean(false)) {
                    routeItemsThroughCart(userId, payload.get("items"));
                }
                OrderVO order = orderService.create(userId, payload.get("addressId").asLong());
                yield Map.of("action", "CREATE_ORDER", "order", order);
            }
            default -> throw new BusinessException("error.agent.action.notfound");
        };
    }

    @Override
    public void cancel(Long userId, String token) {
        actionTokens.cancel(token, userId);
    }

    /**
     * Direct "buy now": select exactly the confirmed items in the cart, then
     * let OrderService.create consume them with its full validation.
     */
    private void routeItemsThroughCart(Long userId, JsonNode items) {
        cartMapper.update(null, new LambdaUpdateWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .set(Cart::getSelected, 0));
        for (JsonNode item : items) {
            long productId = item.get("productId").asLong();
            int quantity = item.get("quantity").asInt();
            Cart existing = cartMapper.selectOne(new LambdaQueryWrapper<Cart>()
                    .eq(Cart::getUserId, userId)
                    .eq(Cart::getProductId, productId));
            if (existing == null) {
                Cart cart = new Cart();
                cart.setUserId(userId);
                cart.setProductId(productId);
                cart.setQuantity(quantity);
                cart.setSelected(1);
                cartMapper.insert(cart);
            } else {
                existing.setQuantity(quantity);
                existing.setSelected(1);
                cartMapper.updateById(existing);
            }
        }
    }
}
