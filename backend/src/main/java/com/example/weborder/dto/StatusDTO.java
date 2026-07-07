package com.example.weborder.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** Generic body for enable/disable style endpoints: { "status": 0 | 1 } */
@Data
public class StatusDTO {

    @NotNull(message = "{v.required}")
    @Min(value = 0, message = "{v.range01}")
    @Max(value = 1, message = "{v.range01}")
    private Integer status;
}
