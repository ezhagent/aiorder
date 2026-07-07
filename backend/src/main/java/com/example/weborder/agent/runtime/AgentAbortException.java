package com.example.weborder.agent.runtime;

import com.example.weborder.agent.AgentErrorType;
import lombok.Getter;

/** Aborts the current run (budget exhausted / unrecoverable) → fallback path. */
@Getter
public class AgentAbortException extends RuntimeException {

    private final AgentErrorType errorType;

    public AgentAbortException(AgentErrorType errorType, String detail) {
        super(detail);
        this.errorType = errorType;
    }
}
