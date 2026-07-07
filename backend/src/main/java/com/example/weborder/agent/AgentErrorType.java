package com.example.weborder.agent;

/**
 * Deterministic failure classification for the agent runtime.
 * See docs/agent/model-loop-state-machine.md (failure matrix).
 */
public enum AgentErrorType {
    INVALID_TOOL_NAME,
    INVALID_TOOL_ARGS,
    TOOL_EXECUTION_ERROR,
    EMPTY_RESULT,
    MODEL_TIMEOUT,
    MODEL_HTTP_ERROR,
    MODEL_BAD_OUTPUT,
    SAFETY_UNAVAILABLE,
    BUDGET_EXHAUSTED
}
