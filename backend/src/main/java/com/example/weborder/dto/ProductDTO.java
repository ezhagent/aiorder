package com.example.weborder.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class ProductDTO {

    @NotNull(message = "must not be null")
    private Long categoryId;

    @NotBlank(message = "must not be blank")
    @Size(max = 100, message = "length must be at most 100 characters")
    private String name;

    @Size(max = 200, message = "length must be at most 200 characters")
    private String subtitle;

    private String description;

    @NotNull(message = "must not be null")
    @DecimalMin(value = "0.01", message = "must be at least 0.01")
    private BigDecimal price;

    @NotNull(message = "must not be null")
    @Min(value = 0, message = "cannot be negative")
    private Integer stock;

    @Size(max = 255, message = "length must be at most 255 characters")
    private String image;

    @Min(value = 0, message = "must be 0 or 1")
    @Max(value = 1, message = "must be 0 or 1")
    private Integer status = 1;
}
