package com.example.weborder.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** The order is created from the user's currently selected cart items. */
@Data
public class OrderCreateDTO {

    @NotNull(message = "{v.required}")
    private Long addressId;
}
