package com.example.weborder.agent.runtime;

import com.example.weborder.agent.gateway.ChatMessage;
import com.example.weborder.agent.gateway.ChatResult;
import com.example.weborder.agent.gateway.ModelGateway;
import com.example.weborder.agent.tool.RiskLevel;
import com.fasterxml.jackson.databind.JsonNode;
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
            ObjectNode proposal = mapper.createObjectNode();
            proposal.put("tool", toolName);
            proposal.set("arguments", args);
            proposal.put("riskLevel", riskLevel.name());
            proposal.put("userId", run.getUserId());
            SafetyDecision decision = consult(resolved.get(),
                    "PROPOSED_ACTION: " + proposal, riskLevel);
            run.getModelCalls().incrementAndGet();
            return decision;
        } catch (Exception e) {
            // any safety-model trouble (gateway, config, parsing) fails closed
            // — it must never abort the run or leak as a server error
            log.warn("safety review failed, failing closed: {}", e.toString());
            return new SafetyDecision("REQUIRE_CONFIRMATION", riskLevel,
                    "SAFETY_UNAVAILABLE", false);
        }
    }

    /**
     * Second safety pass, run OUTSIDE the model loop at the moment the user
     * confirms a prepared action (possibly with an adjusted product selection).
     * The mandatory human confirmation has already happened, so the model can
     * only escalate to DENY; if it is unavailable the deterministic
     * re-validation in the business service remains the authority.
     */
    public SafetyDecision reviewConfirmation(Long userId, String action, JsonNode payload,
                                             RiskLevel riskLevel) {
        var resolved = slotResolver.resolve("SAFETY_GUARDIAN");
        if (resolved.isEmpty()) {
            return new SafetyDecision("ALLOW", riskLevel, "SAFETY_UNAVAILABLE", false);
        }
        try {
            ObjectNode proposal = mapper.createObjectNode();
            proposal.put("action", action);
            proposal.set("payload", payload);
            proposal.put("riskLevel", riskLevel.name());
            proposal.put("userId", userId);
            proposal.put("userConfirmed", true);
            SafetyDecision decision = consult(resolved.get(),
                    "CONFIRM_ACTION: " + proposal, riskLevel);
            if (decision.denied()) {
                return decision;
            }
            return new SafetyDecision("ALLOW", riskLevel, decision.reasonCode(),
                    decision.modelConsulted());
        } catch (Exception e) {
            // the user has explicitly confirmed and the business service
            // re-validates everything; a broken safety model must never turn
            // the confirm click into a server error
            log.warn("safety review failed at confirm time, proceeding on "
                    + "deterministic validation: {}", e.toString());
            return new SafetyDecision("ALLOW", riskLevel, "SAFETY_UNAVAILABLE", false);
        }
    }

    /** one model consultation; DENY wins, anything else keeps the confirmation */
    private SafetyDecision consult(ModelSlotResolver.ResolvedSlot slot, String message,
                                   RiskLevel riskLevel) {
        String system = promptManager.render(slot.template(), java.util.Map.of(), List.of());
        ChatResult result = gateway.chat(slot.provider(), slot.slot(), null,
                List.of(ChatMessage.system(system), ChatMessage.user(message)), true);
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
    }
}
