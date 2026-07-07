package com.example.weborder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterDTO {

    @NotBlank(message = "{v.required}")
    @Size(min = 3, max = 20, message = "{v.size}")
    private String username;

    @NotBlank(message = "{v.required}")
    @Size(min = 6, max = 32, message = "{v.size}")
    private String password;

    @Size(max = 50, message = "{v.maxlength}")
    private String nickname;
}
