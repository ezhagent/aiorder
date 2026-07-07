package com.example.weborder.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginDTO {

    @NotBlank(message = "{v.required}")
    private String username;

    @NotBlank(message = "{v.required}")
    private String password;
}
