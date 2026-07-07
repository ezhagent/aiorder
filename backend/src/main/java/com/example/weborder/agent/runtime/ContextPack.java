package com.example.weborder.agent.runtime;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * Structured session context (persisted as agent_session.state_json).
 * See docs/agent/conversation-context-design.md.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ContextPack {

    private String responseLanguage;

    private String currentIntent;

    /** budgetMax / usage / preferences — shape owned by the orchestrator output */
    private Map<String, Object> activeConstraints = new LinkedHashMap<>();

    private List<Long> candidateProductIds = new ArrayList<>();

    private List<Long> pinnedProductIds = new ArrayList<>();

    private List<Long> rejectedProductIds = new ArrayList<>();

    private String sessionSummary;

    /** last hydratable UI plan, for state rebuild after reload */
    private JsonNode lastUiPlan;

    private List<Map<String, Object>> pendingActions = new ArrayList<>();
}
