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

    @NotNull(message = "{v.required}")
    private Long categoryId;

    @NotBlank(message = "{v.required}")
    @Size(max = 100, message = "{v.maxlength}")
    private String name;

    @Size(max = 200, message = "{v.maxlength}")
    private String subtitle;

    private String description;

    @NotNull(message = "{v.required}")
    @DecimalMin(value = "0.01", message = "{v.min}")
    private BigDecimal price;

    @NotNull(message = "{v.required}")
    @Min(value = 0, message = "{v.min}")
    private Integer stock;

    @Size(max = 255, message = "{v.maxlength}")
    private String image;

    @Min(value = 0, message = "{v.range01}")
    @Max(value = 1, message = "{v.range01}")
    private Integer status = 1;
}
