package com.example.weborder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.entity.Address;
import com.example.weborder.entity.Cart;
import com.example.weborder.entity.Order;
import com.example.weborder.entity.OrderItem;
import com.example.weborder.entity.Product;
import com.example.weborder.entity.User;
import com.example.weborder.enums.OrderStatus;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.AddressMapper;
import com.example.weborder.mapper.CartMapper;
import com.example.weborder.mapper.OrderItemMapper;
import com.example.weborder.mapper.OrderMapper;
import com.example.weborder.mapper.ProductMapper;
import com.example.weborder.mapper.UserMapper;
import com.example.weborder.service.OrderService;
import com.example.weborder.vo.OrderVO;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CartMapper cartMapper;
    private final ProductMapper productMapper;
    private final AddressMapper addressMapper;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public OrderVO create(Long userId, Long addressId) {
        Address address = addressMapper.selectById(addressId);
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BusinessException("error.address.notfound");
        }
        List<Cart> carts = cartMapper.selectList(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .eq(Cart::getSelected, 1));
        if (carts.isEmpty()) {
            throw new BusinessException("error.cart.empty");
        }

        // recalculate the total from database prices; never trust frontend amounts
        BigDecimal total = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();
        for (Cart cart : carts) {
            Product product = productMapper.selectById(cart.getProductId());
            if (product == null || product.getStatus() != ProductStatus.ON_SALE) {
                throw new BusinessException("error.product.unavailable",
                        product == null ? "#" + cart.getProductId() : product.getName());
            }
            if (cart.getQuantity() > product.getStock()) {
                throw new BusinessException("error.stock.insufficient",
                        product.getName(), product.getStock());
            }
            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(cart.getQuantity()));
            total = total.add(subtotal);

            OrderItem item = new OrderItem();
            item.setProductId(product.getId());
            item.setProductName(product.getName());
            item.setProductImage(product.getImage());
            item.setProductPrice(product.getPrice());
            item.setQuantity(cart.getQuantity());
            item.setSubtotal(subtotal);
            items.add(item);
        }

        Order order = new Order();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setTotalAmount(total);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setReceiverName(address.getReceiver());
        order.setReceiverPhone(address.getPhone());
        order.setReceiverAddress(address.getProvince() + " " + address.getCity() + " "
                + address.getDistrict() + " " + address.getDetailAddress());
        order.setCreateTime(LocalDateTime.now());
        orderMapper.insert(order);

        for (OrderItem item : items) {
            item.setOrderId(order.getId());
            orderItemMapper.insert(item);
            // atomic deduction; 0 affected rows means a concurrent order took the stock
            int affected = productMapper.deductStock(item.getProductId(), item.getQuantity());
            if (affected == 0) {
                Product current = productMapper.selectById(item.getProductId());
                throw new BusinessException("error.stock.insufficient",
                        item.getProductName(), current == null ? 0 : current.getStock());
            }
        }

        cartMapper.delete(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .eq(Cart::getSelected, 1));

        return OrderVO.from(order, items);
    }

    @Override
    public Page<OrderVO> page(Long userId, int page, int size, String status) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .eq(StringUtils.hasText(status), Order::getStatus, parseStatus(status))
                .orderByDesc(Order::getId);
        return toVoPage(orderMapper.selectPage(new Page<>(page, size), wrapper), false);
    }

    @Override
    public OrderVO detail(Long userId, Long orderId) {
        Order order = getOwnOrder(userId, orderId);
        return OrderVO.from(order, itemsOf(orderId));
    }

    @Override
    @Transactional
    public void pay(Long userId, Long orderId) {
        Order order = getOwnOrder(userId, orderId);
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("error.order.paynotallowed");
        }
        order.setStatus(OrderStatus.PENDING_SHIPMENT);
        order.setPayTime(LocalDateTime.now());
        orderMapper.updateById(order);
        // accumulate product sales counters once the order is paid
        for (OrderItem item : itemsOf(orderId)) {
            productMapper.increaseSales(item.getProductId(), item.getQuantity());
        }
    }

    @Override
    @Transactional
    public void cancel(Long userId, Long orderId) {
        Order order = getOwnOrder(userId, orderId);
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("error.order.cancelnotallowed");
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelTime(LocalDateTime.now());
        orderMapper.updateById(order);
        // stock was deducted at creation time, so give it back
        for (OrderItem item : itemsOf(orderId)) {
            productMapper.restoreStock(item.getProductId(), item.getQuantity());
        }
    }

    @Override
    public void confirmReceipt(Long userId, Long orderId) {
        Order order = getOwnOrder(userId, orderId);
        if (order.getStatus() != OrderStatus.SHIPPED) {
            throw new BusinessException("error.order.confirmnotallowed");
        }
        order.setStatus(OrderStatus.COMPLETED);
        order.setFinishTime(LocalDateTime.now());
        orderMapper.updateById(order);
    }

    @Override
    public Page<OrderVO> adminPage(int page, int size, String status, String orderNo) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(StringUtils.hasText(status), Order::getStatus, parseStatus(status))
                .like(StringUtils.hasText(orderNo), Order::getOrderNo, orderNo)
                .orderByDesc(Order::getId);
        return toVoPage(orderMapper.selectPage(new Page<>(page, size), wrapper), true);
    }

    @Override
    public OrderVO adminDetail(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("error.order.notfound");
        }
        OrderVO vo = OrderVO.from(order, itemsOf(orderId));
        User user = userMapper.selectById(order.getUserId());
        vo.setUsername(user == null ? null : user.getUsername());
        return vo;
    }

    @Override
    public void ship(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("error.order.notfound");
        }
        if (order.getStatus() != OrderStatus.PENDING_SHIPMENT) {
            throw new BusinessException("error.order.shipnotallowed");
        }
        order.setStatus(OrderStatus.SHIPPED);
        order.setShipTime(LocalDateTime.now());
        orderMapper.updateById(order);
    }

    private Page<OrderVO> toVoPage(Page<Order> orderPage, boolean withUsername) {
        Page<OrderVO> voPage = new Page<>(orderPage.getCurrent(), orderPage.getSize(), orderPage.getTotal());
        List<Order> orders = orderPage.getRecords();
        if (orders.isEmpty()) {
            voPage.setRecords(List.of());
            return voPage;
        }
        List<Long> orderIds = orders.stream().map(Order::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderItemMapper.selectList(
                        new LambdaQueryWrapper<OrderItem>().in(OrderItem::getOrderId, orderIds))
                .stream().collect(Collectors.groupingBy(OrderItem::getOrderId));
        Map<Long, String> usernames = withUsername
                ? userMapper.selectBatchIds(orders.stream().map(Order::getUserId).distinct().toList())
                        .stream().collect(Collectors.toMap(User::getId, User::getUsername))
                : Map.of();
        voPage.setRecords(orders.stream().map(order -> {
            OrderVO vo = OrderVO.from(order, itemsByOrder.getOrDefault(order.getId(), List.of()));
            if (withUsername) {
                vo.setUsername(usernames.get(order.getUserId()));
            }
            return vo;
        }).toList());
        return voPage;
    }

    private List<OrderItem> itemsOf(Long orderId) {
        return orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
    }

    private Order getOwnOrder(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException("error.order.notfound");
        }
        return order;
    }

    private OrderStatus parseStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return null;
        }
        try {
            return OrderStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new BusinessException("error.order.unknownstatus", status);
        }
    }

    private String generateOrderNo() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%05d", ThreadLocalRandom.current().nextInt(100000));
    }
}
