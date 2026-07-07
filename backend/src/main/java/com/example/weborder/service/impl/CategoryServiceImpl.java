package com.example.weborder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.dto.CategoryDTO;
import com.example.weborder.entity.Category;
import com.example.weborder.entity.Product;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.CategoryMapper;
import com.example.weborder.mapper.ProductMapper;
import com.example.weborder.service.CategoryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryMapper categoryMapper;
    private final ProductMapper productMapper;

    @Override
    public List<Category> listEnabled() {
        return categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getStatus, 1)
                .orderByAsc(Category::getSort, Category::getId));
    }

    @Override
    public List<Category> listAll() {
        return categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .orderByAsc(Category::getSort, Category::getId));
    }

    @Override
    public Category create(CategoryDTO dto) {
        Category category = new Category();
        category.setName(dto.getName());
        category.setSort(dto.getSort());
        category.setStatus(dto.getStatus());
        categoryMapper.insert(category);
        return category;
    }

    @Override
    public Category update(Long id, CategoryDTO dto) {
        Category category = getOrThrow(id);
        category.setName(dto.getName());
        category.setSort(dto.getSort());
        category.setStatus(dto.getStatus());
        categoryMapper.updateById(category);
        return category;
    }

    @Override
    public void delete(Long id) {
        getOrThrow(id);
        Long productCount = productMapper.selectCount(
                new LambdaQueryWrapper<Product>().eq(Product::getCategoryId, id));
        if (productCount > 0) {
            throw new BusinessException("cannot delete: this category still contains products");
        }
        categoryMapper.deleteById(id);
    }

    private Category getOrThrow(Long id) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException("category not found");
        }
        return category;
    }
}
