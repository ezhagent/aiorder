package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.weborder.enums.ProductStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

@Data
@TableName("product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long categoryId;

    private String name;

    private String subtitle;

    private String description;

    private BigDecimal price;

    private Integer stock;

    private String image;

    private Integer sales;

    private ProductStatus status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /** specification rows, loaded where the API needs them (detail, admin) */
    @TableField(exist = false)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ProductSpec> specs;
}
