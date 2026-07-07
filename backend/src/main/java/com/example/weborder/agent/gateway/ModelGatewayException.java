package com.example.weborder.agent.gateway;

import com.example.weborder.agent.AgentErrorType;
import lombok.Getter;

/** Model call failure with its deterministic classification. */
@Getter
public class ModelGatewayException extends RuntimeException {

    private final AgentErrorType errorType;

    public ModelGatewayException(AgentErrorType errorType, String detail) {
        super(detail);
        this.errorType = errorType;
    }

    public ModelGatewayException(AgentErrorType errorType, String detail, Throwable cause) {
        super(detail, cause);
        this.errorType = errorType;
    }
}
