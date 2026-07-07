package com.example.weborder.agent.runtime;

import com.example.weborder.agent.gateway.ChatMessage;
import com.example.weborder.agent.gateway.ChatResult;
import com.example.weborder.agent.gateway.ModelGateway;
import com.example.weborder.agent.gateway.ModelGatewayException;
import com.example.weborder.agent.tool.RiskLevel;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Risk gate for proposed tool calls. The deterministic table is authoritative:
 * LOW auto-allows without a model; MEDIUM/HIGH always require user
 * confirmation and the Safety model can only escalate (to DENY), never
 * downgrade. Safety model unavailable → fail-closed. See docs/agent/risk-policy.md.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SafetyPolicyEngine {

    public record SafetyDecision(String decision, RiskLevel riskLevel, String reasonCode,
                                 boolean modelConsulted) {

        public boolean denied() {
            return "DENY".equals(decision);
        }
    }

    private final ModelSlotResolver slotResolver;
    private final ModelGateway gateway;
    private final PromptManager promptManager;
    private final JsonSupport jsonSupport;
    private final ObjectMapper mapper;

    public SafetyDecision review(AgentRun run, String toolName, ObjectNode args,
                                 RiskLevel riskLevel) {
        if (riskLevel == RiskLevel.LOW) {
            return new SafetyDecision("ALLOW", riskLevel, "READ_ONLY", false);
        }
        var resolved = slotResolver.resolve("SAFETY_GUARDIAN");
        if (resolved.isEmpty()) {
            // fail-closed: the mandatory confirmation stays in place
            return new SafetyDecision("REQUIRE_CONFIRMATION", riskLevel,
                    "SAFETY_UNAVAILABLE", false);
        }
        try {
            var slot = resolved.get();
            String system = promptManager.render(slot.template(), java.util.Map.of(), List.of());
            ObjectNode proposal = mapper.createObjectNode();
            proposal.put("tool", toolName);
            proposal.set("arguments", args);
            proposal.put("riskLevel", riskLevel.name());
            proposal.put("userId", run.getUserId());
            ChatResult result = gateway.chat(slot.provider(), slot.slot(), null,
                    List.of(ChatMessage.system(system),
                            ChatMessage.user("PROPOSED_ACTION: " + proposal)), true);
            run.getModelCalls().incrementAndGet();
            ObjectNode verdict = jsonSupport.extractObject(result.getContent());
            if (verdict == null) {
                return new SafetyDecision("REQUIRE_CONFIRMATION", riskLevel,
                        "SAFETY_BAD_OUTPUT", true);
            }
            String decision = verdict.path("decision").asText("REQUIRE_CONFIRMATION");
            String reason = verdict.path("reasonCode").asText("SAFETY_REVIEW");
            if ("DENY".equals(decision)) {
                return new SafetyDecision("DENY", riskLevel, reason, true);
            }
            // ALLOW from the model cannot downgrade a MEDIUM/HIGH action
            return new SafetyDecision("REQUIRE_CONFIRMATION", riskLevel, reason, true);
        } catch (ModelGatewayException e) {
            log.warn("safety model unavailable, failing closed: {}", e.getMessage());
            return new SafetyDecision("REQUIRE_CONFIRMATION", riskLevel,
                    "SAFETY_UNAVAILABLE", false);
        }
    }
}
