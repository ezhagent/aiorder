package com.example.weborder.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewCreateDTO {

    @NotNull(message = "must not be null")
    private Long orderId;

    @NotNull(message = "must not be null")
    private Long productId;

    @NotNull(message = "must not be null")
    @Min(value = 1, message = "must be between 1 and 5")
    @Max(value = 5, message = "must be between 1 and 5")
    private Integer rating;

    @Size(max = 500, message = "length must be at most 500 characters")
    private String content;
}
