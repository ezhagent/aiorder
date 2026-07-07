package com.example.weborder.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ProductStatus {
    OFF_SHELF(0),
    ON_SALE(1);

    @EnumValue
    @JsonValue
    private final int value;
}
