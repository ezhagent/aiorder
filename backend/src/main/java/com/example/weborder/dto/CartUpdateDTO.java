package com.example.weborder.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CartUpdateDTO {

    @NotNull(message = "{v.required}")
    @Min(value = 1, message = "{v.min}")
    private Integer quantity;
}
