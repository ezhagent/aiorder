package com.example.weborder.exception;

import com.example.weborder.common.Result;
import lombok.Getter;

/**
 * Exception for expected business rule violations (insufficient stock,
 * invalid status transition, duplicate username, ...).
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        this(Result.CODE_BAD_REQUEST, message);
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
