package com.example.weborder.agent.runtime;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.gateway.ChatMessage;
import com.example.weborder.agent.gateway.ChatResult;
import com.example.weborder.agent.gateway.ModelGateway;
import com.example.weborder.agent.gateway.ModelGatewayException;
import com.example.weborder.entity.AgentRecoverySkill;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Picks a recovery skill for a classified failure. The Recovery model (when
 * configured) chooses among the DB skill catalog; its choice is validated
 * against the error type's allowed set. Without a model the priority-ordered
 * catalog decides — recovery works with zero models available.
 * See docs/agent/recovery-skills.md.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecoveryManager {

    public record RecoveryPlan(String skill, String repairHint, boolean modelConsulted) {
    }

    private final com.example.weborder.mapper.AgentRecoverySkillMapper skillMapper;
    private final ModelSlotResolver slotResolver;
    private final ModelGateway gateway;
    private final PromptManager promptManager;
    private final JsonSupport jsonSupport;
    private final ObjectMapper mapper;

    public RecoveryPlan plan(AgentRun run, AgentErrorType errorType, String failedTool,
                             String argumentsJson, String observation) {
        List<AgentRecoverySkill> allowed = skillMapper.selectList(
                new LambdaQueryWrapper<AgentRecoverySkill>()
                        .eq(AgentRecoverySkill::getTriggerErrorType, errorType.name())
                        .eq(AgentRecoverySkill::getEnabled, 1)
                        .orderByDesc(AgentRecoverySkill::getPriority));
        String deterministic = allowed.isEmpty() ? "ask_clarification"
                : allowed.get(0).getSkillName();

        var resolved = slotResolver.resolve("RECOVERY_MANAGER");
        if (resolved.isEmpty() || allowed.size() < 2) {
            // nothing for a model to choose between, or no model configured
            return new RecoveryPlan(deterministic, null, false);
        }
        try {
            var slot = resolved.get();
            String system = promptManager.render(slot.template(), Map.of(), List.of());
            ObjectNode failedStep = mapper.createObjectNode();
            failedStep.put("tool", failedTool);
            failedStep.put("arguments", argumentsJson);
            failedStep.put("errorType", errorType.name());
            failedStep.put("observation", observation);
            failedStep.put("remainingRetries",
                    AgentRun.MAX_RECOVERIES - run.getRecoveries().get());
            failedStep.set("availableSkills", mapper.valueToTree(
                    allowed.stream().map(AgentRecoverySkill::getSkillName).toList()));
            ChatResult result = gateway.chat(slot.provider(), slot.slot(), null,
                    List.of(ChatMessage.system(system),
                            ChatMessage.user("FAILED_STEP: " + failedStep)), true);
            run.getModelCalls().incrementAndGet();
            ObjectNode verdict = jsonSupport.extractObject(result.getContent());
            if (verdict != null) {
                String skill = verdict.path("skill").asText(null);
                boolean valid = skill != null && allowed.stream()
                        .anyMatch(s -> s.getSkillName().equals(skill));
                if (valid) {
                    return new RecoveryPlan(skill,
                            verdict.path("repairHint").asText(null), true);
                }
            }
        } catch (ModelGatewayException e) {
            log.warn("recovery model unavailable, using deterministic skill: {}", e.getMessage());
        }
        return new RecoveryPlan(deterministic, null, false);
    }
}
