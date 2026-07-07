package com.example.weborder.vo;

import java.math.BigDecimal;
import lombok.Data;

/** Cart row joined with current product information. */
@Data
public class CartItemVO {

    private Long id;
    private Long productId;
    private String productName;
    private String productImage;
    private BigDecimal price;
    private Integer stock;
    /** whether the product is still on sale; off-shelf items cannot be checked out */
    private Integer productStatus;
    private Integer quantity;
    private Integer selected;
    private BigDecimal subtotal;
}
