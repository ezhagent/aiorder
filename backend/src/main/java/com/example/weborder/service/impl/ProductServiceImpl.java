package com.example.weborder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.dto.ProductDTO;
import com.example.weborder.entity.Cart;
import com.example.weborder.entity.Category;
import com.example.weborder.entity.Product;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.CartMapper;
import com.example.weborder.mapper.CategoryMapper;
import com.example.weborder.mapper.ProductMapper;
import com.example.weborder.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final CartMapper cartMapper;

    @Override
    public Page<Product> storePage(int page, int size, Long categoryId, String keyword, String sort) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, ProductStatus.ON_SALE)
                .eq(categoryId != null, Product::getCategoryId, categoryId)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(Product::getName, keyword)
                        .or().like(Product::getSubtitle, keyword));
        switch (sort == null ? "" : sort) {
            case "price_asc" -> wrapper.orderByAsc(Product::getPrice);
            case "price_desc" -> wrapper.orderByDesc(Product::getPrice);
            case "sales" -> wrapper.orderByDesc(Product::getSales);
            default -> wrapper.orderByDesc(Product::getId);
        }
        return productMapper.selectPage(new Page<>(page, size), wrapper);
    }

    @Override
    public Product storeDetail(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null || product.getStatus() != ProductStatus.ON_SALE) {
            throw new BusinessException("product not found or no longer available");
        }
        return product;
    }

    @Override
    public Page<Product> adminPage(int page, int size, Long categoryId, String keyword, Integer status) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(categoryId != null, Product::getCategoryId, categoryId)
                .like(StringUtils.hasText(keyword), Product::getName, keyword)
                .eq(status != null, Product::getStatus,
                        status != null && status == 1 ? ProductStatus.ON_SALE : ProductStatus.OFF_SHELF)
                .orderByDesc(Product::getId);
        return productMapper.selectPage(new Page<>(page, size), wrapper);
    }

    @Override
    public Product create(ProductDTO dto) {
        checkCategory(dto.getCategoryId());
        Product product = new Product();
        applyDto(product, dto);
        product.setSales(0);
        productMapper.insert(product);
        return product;
    }

    @Override
    public Product update(Long id, ProductDTO dto) {
        Product product = getOrThrow(id);
        checkCategory(dto.getCategoryId());
        applyDto(product, dto);
        productMapper.updateById(product);
        return product;
    }

    @Override
    @Transactional
    public void delete(Long id) {
        getOrThrow(id);
        productMapper.deleteById(id);
        // remove dangling cart entries; historical orders keep their own snapshot
        cartMapper.delete(new LambdaQueryWrapper<Cart>().eq(Cart::getProductId, id));
    }

    @Override
    public void updateStatus(Long id, int status) {
        Product product = getOrThrow(id);
        product.setStatus(status == 1 ? ProductStatus.ON_SALE : ProductStatus.OFF_SHELF);
        productMapper.updateById(product);
    }

    private void applyDto(Product product, ProductDTO dto) {
        product.setCategoryId(dto.getCategoryId());
        product.setName(dto.getName());
        product.setSubtitle(dto.getSubtitle());
        product.setDescription(dto.getDescription());
        product.setPrice(dto.getPrice());
        product.setStock(dto.getStock());
        product.setImage(dto.getImage());
        product.setStatus(dto.getStatus() != null && dto.getStatus() == 1
                ? ProductStatus.ON_SALE : ProductStatus.OFF_SHELF);
    }

    private void checkCategory(Long categoryId) {
        Category category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BusinessException("category not found");
        }
    }

    private Product getOrThrow(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException("product not found");
        }
        return product;
    }
}
