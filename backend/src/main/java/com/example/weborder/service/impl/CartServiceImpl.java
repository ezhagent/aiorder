package com.example.weborder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.dto.CartAddDTO;
import com.example.weborder.entity.Cart;
import com.example.weborder.entity.Product;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.CartMapper;
import com.example.weborder.mapper.ProductMapper;
import com.example.weborder.service.CartService;
import com.example.weborder.vo.CartItemVO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

    private final CartMapper cartMapper;
    private final ProductMapper productMapper;

    @Override
    public List<CartItemVO> list(Long userId) {
        List<Cart> carts = cartMapper.selectList(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .orderByDesc(Cart::getId));
        if (carts.isEmpty()) {
            return List.of();
        }
        List<Long> productIds = carts.stream().map(Cart::getProductId).toList();
        Map<Long, Product> products = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        return carts.stream().map(cart -> {
            Product product = products.get(cart.getProductId());
            CartItemVO vo = new CartItemVO();
            vo.setId(cart.getId());
            vo.setProductId(cart.getProductId());
            vo.setQuantity(cart.getQuantity());
            vo.setSelected(cart.getSelected());
            if (product != null) {
                vo.setProductName(product.getName());
                vo.setProductImage(product.getImage());
                vo.setPrice(product.getPrice());
                vo.setStock(product.getStock());
                vo.setProductStatus(product.getStatus().getValue());
                vo.setSubtotal(product.getPrice().multiply(BigDecimal.valueOf(cart.getQuantity())));
            } else {
                // product was deleted; show as unavailable
                vo.setProductName("(product no longer exists)");
                vo.setStock(0);
                vo.setProductStatus(0);
                vo.setPrice(BigDecimal.ZERO);
                vo.setSubtotal(BigDecimal.ZERO);
            }
            return vo;
        }).toList();
    }

    @Override
    public void add(Long userId, CartAddDTO dto) {
        Product product = productMapper.selectById(dto.getProductId());
        if (product == null || product.getStatus() != ProductStatus.ON_SALE) {
            throw new BusinessException("product not found or no longer available");
        }
        Cart existing = cartMapper.selectOne(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .eq(Cart::getProductId, dto.getProductId()));
        int newQuantity = dto.getQuantity() + (existing == null ? 0 : existing.getQuantity());
        if (newQuantity > product.getStock()) {
            throw new BusinessException("insufficient stock: only " + product.getStock() + " left");
        }
        if (existing == null) {
            Cart cart = new Cart();
            cart.setUserId(userId);
            cart.setProductId(dto.getProductId());
            cart.setQuantity(dto.getQuantity());
            cart.setSelected(1);
            cartMapper.insert(cart);
        } else {
            existing.setQuantity(newQuantity);
            cartMapper.updateById(existing);
        }
    }

    @Override
    public void updateQuantity(Long userId, Long cartId, int quantity) {
        Cart cart = getOwnCart(userId, cartId);
        Product product = productMapper.selectById(cart.getProductId());
        if (product == null || product.getStatus() != ProductStatus.ON_SALE) {
            throw new BusinessException("product not found or no longer available");
        }
        if (quantity > product.getStock()) {
            throw new BusinessException("insufficient stock: only " + product.getStock() + " left");
        }
        cart.setQuantity(quantity);
        cartMapper.updateById(cart);
    }

    @Override
    public void remove(Long userId, Long cartId) {
        Cart cart = getOwnCart(userId, cartId);
        cartMapper.deleteById(cart.getId());
    }

    @Override
    public void updateSelected(Long userId, Long cartId, int selected) {
        Cart cart = getOwnCart(userId, cartId);
        cart.setSelected(selected);
        cartMapper.updateById(cart);
    }

    private Cart getOwnCart(Long userId, Long cartId) {
        Cart cart = cartMapper.selectById(cartId);
        if (cart == null || !cart.getUserId().equals(userId)) {
            throw new BusinessException("cart item not found");
        }
        return cart;
    }
}
