package com.example.weborder.agent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.weborder.dto.CartAddDTO;
import com.example.weborder.entity.Cart;
import com.example.weborder.mapper.CartMapper;
import com.example.weborder.service.CartService;
import com.example.weborder.service.OrderService;
import com.example.weborder.vo.OrderVO;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional execution of confirmed actions, separated from
 * AgentActionServiceImpl so the action log can be written outside the
 * business transaction (a failed execution must still leave a FAILED row).
 */
@Component
@RequiredArgsConstructor
public class AgentActionExecutor {

    private final CartService cartService;
    private final OrderService orderService;
    private final CartMapper cartMapper;

    @Transactional
    public Map<String, Object> addToCart(Long userId, List<JsonNode> items) {
        List<Long> productIds = new ArrayList<>();
        for (JsonNode item : items) {
            CartAddDTO dto = new CartAddDTO();
            dto.setProductId(item.get("productId").asLong());
            dto.setQuantity(item.get("quantity").asInt());
            cartService.add(userId, dto);
            productIds.add(dto.getProductId());
        }
        return Map.of("action", "ADD_TO_CART", "productIds", productIds,
                "count", productIds.size());
    }

    @Transactional
    public Map<String, Object> createOrder(Long userId, Long addressId, List<JsonNode> items) {
        routeItemsThroughCart(userId, items);
        OrderVO order = orderService.create(userId, addressId);
        return Map.of("action", "CREATE_ORDER", "order", order);
    }

    @Transactional
    public Map<String, Object> payOrder(Long userId, Long orderId) {
        // ownership + PENDING_PAYMENT transition enforced by OrderService.pay
        orderService.pay(userId, orderId);
        OrderVO order = orderService.detail(userId, orderId);
        return Map.of("action", "PAY_ORDER", "order", order);
    }

    /**
     * Select exactly the confirmed items in the cart, then let
     * OrderService.create consume them with its full validation.
     */
    private void routeItemsThroughCart(Long userId, List<JsonNode> items) {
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
