package com.example.weborder.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryDTO {

    @NotBlank(message = "must not be blank")
    @Size(max = 50, message = "length must be at most 50 characters")
    private String name;

    private Integer sort = 0;

    @Min(value = 0, message = "must be 0 or 1")
    @Max(value = 1, message = "must be 0 or 1")
    private Integer status = 1;
}
