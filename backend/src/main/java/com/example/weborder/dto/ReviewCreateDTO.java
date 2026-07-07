package com.example.weborder.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewCreateDTO {

    @NotNull(message = "{v.required}")
    private Long orderId;

    @NotNull(message = "{v.required}")
    private Long productId;

    @NotNull(message = "{v.required}")
    @Min(value = 1, message = "{v.rating}")
    @Max(value = 5, message = "{v.rating}")
    private Integer rating;

    @Size(max = 500, message = "{v.maxlength}")
    private String content;
}
