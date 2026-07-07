package com.example.weborder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterDTO {

    @NotBlank(message = "must not be blank")
    @Size(min = 3, max = 20, message = "length must be 3-20 characters")
    private String username;

    @NotBlank(message = "must not be blank")
    @Size(min = 6, max = 32, message = "length must be 6-32 characters")
    private String password;

    @Size(max = 50, message = "length must be at most 50 characters")
    private String nickname;
}
