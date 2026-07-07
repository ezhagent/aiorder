package com.example.weborder.agent.tool;

import com.example.weborder.agent.AgentErrorType;
import lombok.Getter;

/** Tool failure carrying its deterministic classification. */
@Getter
public class ToolException extends RuntimeException {

    private final AgentErrorType errorType;

    public ToolException(AgentErrorType errorType, String detail) {
        super(detail);
        this.errorType = errorType;
    }

    public ToolException(AgentErrorType errorType, String detail, Throwable cause) {
        super(detail, cause);
        this.errorType = errorType;
    }
}
