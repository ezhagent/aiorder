package com.example.weborder.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.common.Result;
import com.example.weborder.entity.Product;
import com.example.weborder.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public Result<Page<Product>> list(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "12") int size,
                                      @RequestParam(required = false) Long categoryId,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String sort) {
        return Result.success(productService.storePage(page, size, categoryId, keyword, sort));
    }

    /** Keyword search; same underlying query as the listing endpoint. */
    @GetMapping("/search")
    public Result<Page<Product>> search(@RequestParam String keyword,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "12") int size,
                                        @RequestParam(required = false) String sort) {
        return Result.success(productService.storePage(page, size, null, keyword, sort));
    }

    @GetMapping("/{id}")
    public Result<Product> detail(@PathVariable Long id) {
        return Result.success(productService.storeDetail(id));
    }
}
