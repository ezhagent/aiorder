package com.example.weborder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddressDTO {

    @NotBlank(message = "must not be blank")
    @Size(max = 50, message = "length must be at most 50 characters")
    private String receiver;

    @NotBlank(message = "must not be blank")
    @Size(max = 20, message = "length must be at most 20 characters")
    private String phone;

    @NotBlank(message = "must not be blank")
    private String province;

    @NotBlank(message = "must not be blank")
    private String city;

    @NotBlank(message = "must not be blank")
    private String district;

    @NotBlank(message = "must not be blank")
    @Size(max = 200, message = "length must be at most 200 characters")
    private String detailAddress;

    private Integer isDefault = 0;
}
