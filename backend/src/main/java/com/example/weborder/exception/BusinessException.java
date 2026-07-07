package com.example.weborder.exception;

import com.example.weborder.common.Result;
import lombok.Getter;

/**
 * Exception for expected business rule violations. The message is a
 * MessageSource key (e.g. "error.stock.insufficient") resolved to the request
 * locale by the global exception handler; args fill the {0}, {1} placeholders.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;
    private final transient Object[] args;

    public BusinessException(String messageKey, Object... args) {
        this(Result.CODE_BAD_REQUEST, messageKey, args);
    }

    public BusinessException(int code, String messageKey, Object... args) {
        super(messageKey);
        this.code = code;
        this.args = args;
    }
}
