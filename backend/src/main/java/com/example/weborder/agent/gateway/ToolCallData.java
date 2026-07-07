package com.example.weborder.agent.gateway;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A tool call proposed by the model (OpenAI tool_calls entry). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ToolCallData {

    private String id;

    private String name;

    /** raw JSON string as sent by the model */
    private String argumentsJson;
}
