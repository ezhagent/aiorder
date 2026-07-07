package com.example.weborder.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.dto.ReviewCreateDTO;
import com.example.weborder.vo.ReviewVO;

public interface ReviewService {

    void create(Long userId, ReviewCreateDTO dto);

    /** Visible reviews of a product, for the product detail page. */
    Page<ReviewVO> listByProduct(Long productId, int page, int size);

    Page<ReviewVO> adminPage(int page, int size, Long productId);

    void delete(Long reviewId);
}
