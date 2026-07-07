package com.example.weborder.service;

import com.example.weborder.dto.CartAddDTO;
import com.example.weborder.vo.CartItemVO;
import java.util.List;

public interface CartService {

    List<CartItemVO> list(Long userId);

    void add(Long userId, CartAddDTO dto);

    void updateQuantity(Long userId, Long cartId, int quantity);

    void remove(Long userId, Long cartId);

    void updateSelected(Long userId, Long cartId, int selected);
}
