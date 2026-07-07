package com.example.weborder.service;

import com.example.weborder.dto.CategoryDTO;
import com.example.weborder.entity.Category;
import java.util.List;

public interface CategoryService {

    /** Enabled categories for the storefront, ordered by sort. */
    List<Category> listEnabled();

    /** All categories for the admin console. */
    List<Category> listAll();

    Category create(CategoryDTO dto);

    Category update(Long id, CategoryDTO dto);

    void delete(Long id);
}
