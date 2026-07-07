package com.example.weborder.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.weborder.entity.Product;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface ProductMapper extends BaseMapper<Product> {

    /**
     * Atomically deducts stock; affects 0 rows when the remaining stock is
     * insufficient, which callers must treat as a failure.
     */
    @Update("UPDATE product SET stock = stock - #{quantity} WHERE id = #{productId} AND stock >= #{quantity}")
    int deductStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    @Update("UPDATE product SET stock = stock + #{quantity} WHERE id = #{productId}")
    int restoreStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    @Update("UPDATE product SET sales = sales + #{quantity} WHERE id = #{productId}")
    int increaseSales(@Param("productId") Long productId, @Param("quantity") int quantity);
}
