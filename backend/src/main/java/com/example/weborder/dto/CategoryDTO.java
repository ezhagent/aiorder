package com.example.weborder.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryDTO {

    @NotBlank(message = "{v.required}")
    @Size(max = 50, message = "{v.maxlength}")
    private String name;

    private Integer sort = 0;

    @Min(value = 0, message = "{v.range01}")
    @Max(value = 1, message = "{v.range01}")
    private Integer status = 1;
}
