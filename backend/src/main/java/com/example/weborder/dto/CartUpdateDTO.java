package com.example.weborder.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CartUpdateDTO {

    @NotNull(message = "must not be null")
    @Min(value = 1, message = "must be at least 1")
    private Integer quantity;
}
