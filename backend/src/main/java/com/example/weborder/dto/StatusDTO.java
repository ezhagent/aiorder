package com.example.weborder.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** Generic body for enable/disable style endpoints: { "status": 0 | 1 } */
@Data
public class StatusDTO {

    @NotNull(message = "must not be null")
    @Min(value = 0, message = "must be 0 or 1")
    @Max(value = 1, message = "must be 0 or 1")
    private Integer status;
}
