package com.example.weborder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.dto.ReviewCreateDTO;
import com.example.weborder.entity.Order;
import com.example.weborder.entity.OrderItem;
import com.example.weborder.entity.Product;
import com.example.weborder.entity.Review;
import com.example.weborder.entity.User;
import com.example.weborder.enums.OrderStatus;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.OrderItemMapper;
import com.example.weborder.mapper.OrderMapper;
import com.example.weborder.mapper.ProductMapper;
import com.example.weborder.mapper.ReviewMapper;
import com.example.weborder.mapper.UserMapper;
import com.example.weborder.service.ReviewService;
import com.example.weborder.vo.ReviewVO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewMapper reviewMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final UserMapper userMapper;
    private final ProductMapper productMapper;

    @Override
    public void create(Long userId, ReviewCreateDTO dto) {
        Order order = orderMapper.selectById(dto.getOrderId());
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException("order not found");
        }
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw new BusinessException("only completed orders can be reviewed");
        }
        Long purchased = orderItemMapper.selectCount(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, dto.getOrderId())
                .eq(OrderItem::getProductId, dto.getProductId()));
        if (purchased == 0) {
            throw new BusinessException("this product is not part of the given order");
        }
        Long existing = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, dto.getOrderId())
                .eq(Review::getProductId, dto.getProductId()));
        if (existing > 0) {
            throw new BusinessException("you have already reviewed this product for this order");
        }
        Review review = new Review();
        review.setUserId(userId);
        review.setProductId(dto.getProductId());
        review.setOrderId(dto.getOrderId());
        review.setRating(dto.getRating());
        review.setContent(dto.getContent());
        review.setStatus(1);
        review.setCreateTime(LocalDateTime.now());
        reviewMapper.insert(review);
    }

    @Override
    public Page<ReviewVO> listByProduct(Long productId, int page, int size) {
        Page<Review> reviewPage = reviewMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Review>()
                        .eq(Review::getProductId, productId)
                        .eq(Review::getStatus, 1)
                        .orderByDesc(Review::getId));
        return toVoPage(reviewPage, false);
    }

    @Override
    public Page<ReviewVO> adminPage(int page, int size, Long productId) {
        Page<Review> reviewPage = reviewMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Review>()
                        .eq(productId != null, Review::getProductId, productId)
                        .orderByDesc(Review::getId));
        return toVoPage(reviewPage, true);
    }

    @Override
    public void delete(Long reviewId) {
        if (reviewMapper.selectById(reviewId) == null) {
            throw new BusinessException("review not found");
        }
        reviewMapper.deleteById(reviewId);
    }

    private Page<ReviewVO> toVoPage(Page<Review> reviewPage, boolean withProductName) {
        Page<ReviewVO> voPage = new Page<>(reviewPage.getCurrent(), reviewPage.getSize(), reviewPage.getTotal());
        List<Review> reviews = reviewPage.getRecords();
        if (reviews.isEmpty()) {
            voPage.setRecords(List.of());
            return voPage;
        }
        Map<Long, User> users = userMapper.selectBatchIds(
                        reviews.stream().map(Review::getUserId).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, Product> products = withProductName
                ? productMapper.selectBatchIds(reviews.stream().map(Review::getProductId).distinct().toList())
                        .stream().collect(Collectors.toMap(Product::getId, Function.identity()))
                : Map.of();
        voPage.setRecords(reviews.stream().map(review -> {
            ReviewVO vo = new ReviewVO();
            BeanUtils.copyProperties(review, vo);
            User user = users.get(review.getUserId());
            if (user != null) {
                vo.setNickname(user.getNickname());
                vo.setAvatar(user.getAvatar());
            }
            if (withProductName) {
                Product product = products.get(review.getProductId());
                vo.setProductName(product == null ? "(deleted product)" : product.getName());
            }
            return vo;
        }).toList());
        return voPage;
    }
}
