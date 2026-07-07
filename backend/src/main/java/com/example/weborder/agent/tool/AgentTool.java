package com.example.weborder.agent.tool;

import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * A schema-defined business tool the agent may call. Implementations must be
 * stateless Spring beans, must reuse the existing service/mapper layer, and
 * must never execute free-form queries. MEDIUM/HIGH tools never mutate — they
 * mint ACTION_CONFIRM tokens (see docs/agent/tool-contracts.md).
 */
public interface AgentTool {

    String name();

    String description();

    /** JSON Schema for the arguments (the OpenAI function "parameters" node). */
    ObjectNode parametersSchema();

    RiskLevel riskLevel();

    /**
     * @param args schema-validated (and possibly coerced) arguments
     * @return compact JSON result for the model; full data stays server-side
     */
    ObjectNode execute(AgentToolContext ctx, ObjectNode args);
}
