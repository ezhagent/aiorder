package com.example.weborder.agent.gateway;

import java.util.List;
import lombok.Data;

/** Parsed result of one chat/completions call. */
@Data
public class ChatResult {

    private String content;

    private List<ToolCallData> toolCalls;

    private String finishReason;

    private String modelName;

    private long latencyMs;

    public boolean hasToolCalls() {
        return toolCalls != null && !toolCalls.isEmpty();
    }
}
