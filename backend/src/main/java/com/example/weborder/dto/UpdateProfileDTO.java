package com.example.weborder.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileDTO {

    @Size(max = 50, message = "{v.maxlength}")
    private String nickname;

    @Size(max = 20, message = "{v.maxlength}")
    private String phone;

    @Size(max = 255, message = "{v.maxlength}")
    private String avatar;
}
