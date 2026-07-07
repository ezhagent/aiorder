package com.example.weborder.agent.tool;

import com.example.weborder.agent.runtime.ContextPack;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * Per-run execution context handed to tools. The userId comes from the
 * Sa-Token login that posted the message — never from model output.
 */
@Data
@AllArgsConstructor
public class AgentToolContext {

    private final Long userId;

    private final Long sessionId;

    private final String responseLanguage;

    private final ContextPack contextPack;
}
