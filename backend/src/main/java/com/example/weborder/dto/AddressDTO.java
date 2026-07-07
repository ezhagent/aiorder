package com.example.weborder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddressDTO {

    @NotBlank(message = "{v.required}")
    @Size(max = 50, message = "{v.maxlength}")
    private String receiver;

    @NotBlank(message = "{v.required}")
    @Size(max = 20, message = "{v.maxlength}")
    private String phone;

    @NotBlank(message = "{v.required}")
    private String province;

    @NotBlank(message = "{v.required}")
    private String city;

    @NotBlank(message = "{v.required}")
    private String district;

    @NotBlank(message = "{v.required}")
    @Size(max = 200, message = "{v.maxlength}")
    private String detailAddress;

    private Integer isDefault = 0;
}
