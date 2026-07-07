package com.example.weborder.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.common.Result;
import com.example.weborder.dto.ReviewCreateDTO;
import com.example.weborder.service.ReviewService;
import com.example.weborder.vo.ReviewVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping("/api/reviews")
    public Result<Void> create(@Valid @RequestBody ReviewCreateDTO dto) {
        reviewService.create(StpUtil.getLoginIdAsLong(), dto);
        return Result.success();
    }

    /** Public: visible reviews shown on the product detail page. */
    @GetMapping("/api/products/{id}/reviews")
    public Result<Page<ReviewVO>> listByProduct(@PathVariable Long id,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return Result.success(reviewService.listByProduct(id, page, size));
    }
}
