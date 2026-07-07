package com.example.weborder.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class LoginVO {

    /** HTTP header name the frontend must send the token in. */
    private String tokenName;

    private String tokenValue;

    private UserVO user;
}
