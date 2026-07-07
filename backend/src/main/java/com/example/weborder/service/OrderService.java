package com.example.weborder.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.vo.OrderVO;

public interface OrderService {

    /** Creates an order from the user's selected cart items. Returns the new order. */
    OrderVO create(Long userId, Long addressId);

    Page<OrderVO> page(Long userId, int page, int size, String status);

    OrderVO detail(Long userId, Long orderId);

    void pay(Long userId, Long orderId);

    void cancel(Long userId, Long orderId);

    void confirmReceipt(Long userId, Long orderId);

    Page<OrderVO> adminPage(int page, int size, String status, String orderNo);

    OrderVO adminDetail(Long orderId);

    void ship(Long orderId);
}
