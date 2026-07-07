package com.example.weborder.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.dto.ProductDTO;
import com.example.weborder.entity.Product;

public interface ProductService {

    /** Storefront listing: only on-sale products. sort: default | price_asc | price_desc | sales */
    Page<Product> storePage(int page, int size, Long categoryId, String keyword, String sort);

    /** Storefront detail: only on-sale products are visible. */
    Product storeDetail(Long id);

    Page<Product> adminPage(int page, int size, Long categoryId, String keyword, Integer status);

    Product create(ProductDTO dto);

    Product update(Long id, ProductDTO dto);

    void delete(Long id);

    void updateStatus(Long id, int status);
}
