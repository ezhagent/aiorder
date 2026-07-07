package com.example.weborder.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileDTO {

    @Size(max = 50, message = "length must be at most 50 characters")
    private String nickname;

    @Size(max = 20, message = "length must be at most 20 characters")
    private String phone;

    @Size(max = 255, message = "length must be at most 255 characters")
    private String avatar;
}
