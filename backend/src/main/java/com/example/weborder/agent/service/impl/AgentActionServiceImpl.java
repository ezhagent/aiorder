package com.example.weborder.agent.service.impl;

import com.example.weborder.agent.runtime.ActionTokenService;
import com.example.weborder.agent.runtime.SafetyPolicyEngine;
import com.example.weborder.agent.service.AgentActionService;
import com.example.weborder.agent.service.AgentSessionService;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.entity.AgentActionLog;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.AgentActionLogMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * The only place agent-prepared actions become real mutations. The full loop
 * chain (docs/agent/risk-policy.md):
 *
 *   orchestrator proposes → safety reviews proposal → user adjusts the
 *   checkbox selection on the confirm card → user clicks confirm →
 *   safety re-reviews the FINAL selection → CartService/OrderService
 *   re-validate and execute → outcome logged + fed back into the session.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentActionServiceImpl implements AgentActionService {

    private final ActionTokenService actionTokens;
    private final SafetyPolicyEngine safetyEngine;
    private final AgentActionExecutor executor;
    private final AgentActionLogMapper actionLogMapper;
    private final AgentSessionService sessionService;
    private final ObjectMapper mapper;

    @Override
    public Map<String, Object> confirm(Long userId, String token, List<Long> selectedProductIds) {
        // validate WITHOUT consuming: an invalid selection or a safety DENY
        // must keep the card alive so the user can adjust and confirm again
        ActionTokenService.PendingAction pending = actionTokens.peek(token, userId);
        ObjectNode payload;
        try {
            payload = (ObjectNode) mapper.readTree(pending.payloadJson());
        } catch (Exception e) {
            throw new BusinessException("error.agent.action.notfound");
        }
        List<JsonNode> items = selectItems(payload, selectedProductIds);
        RiskLevel risk = "CREATE_ORDER".equals(pending.action())
                ? RiskLevel.HIGH : RiskLevel.MEDIUM;

        // safety re-check of the final (possibly adjusted) selection
        ObjectNode finalPayload = payload.deepCopy();
        ArrayNode finalItems = finalPayload.putArray("items");
        items.forEach(finalItems::add);
        SafetyPolicyEngine.SafetyDecision safety =
                safetyEngine.reviewConfirmation(userId, pending.action(), finalPayload, risk);
        if (safety.denied()) {
            record(pending, userId, finalPayload.toString(), null, safety.decision(), "DENIED");
            throw new BusinessException(403, "error.agent.action.denied");
        }

        // point of no return: consume atomically (blocks concurrent double-click)
        actionTokens.consume(token, userId);
        Map<String, Object> result;
        try {
            result = switch (pending.action()) {
                case "ADD_TO_CART" -> executor.addToCart(userId, items);
                case "CREATE_ORDER" -> executor.createOrder(userId,
                        payload.get("addressId").asLong(), items);
                default -> throw new BusinessException("error.agent.action.notfound");
            };
        } catch (BusinessException e) {
            record(pending, userId, finalPayload.toString(), null, safety.decision(), "FAILED");
            throw e;
        }
        record(pending, userId, finalPayload.toString(), toJson(result),
                safety.decision(), "EXECUTED");
        settle(pending, userId, "confirmed", result);
        return result;
    }

    @Override
    public void cancel(Long userId, String token) {
        // peek before cancel so we know the session; cancel stays idempotent
        ActionTokenService.PendingAction pending = null;
        try {
            pending = actionTokens.peek(token, userId);
        } catch (BusinessException ignored) {
            // already gone/expired — nothing to settle
        }
        actionTokens.cancel(token, userId);
        if (pending != null) {
            settle(pending, userId, "cancelled", null);
        }
    }

    /**
     * Keep only the prepared items the user left ticked. The selection can
     * only narrow the reviewed payload — quantities and products cannot be
     * altered client-side; changing them requires asking the assistant again.
     */
    private List<JsonNode> selectItems(ObjectNode payload, List<Long> selectedProductIds) {
        List<JsonNode> items = new ArrayList<>();
        List<Long> preparedIds = new ArrayList<>();
        for (JsonNode item : payload.path("items")) {
            long productId = item.get("productId").asLong();
            preparedIds.add(productId);
            if (selectedProductIds == null || selectedProductIds.contains(productId)) {
                items.add(item);
            }
        }
        if (selectedProductIds != null
                && selectedProductIds.stream().anyMatch(id -> !preparedIds.contains(id))) {
            // ids outside the reviewed payload — reject rather than guess
            throw new BusinessException("error.agent.action.selection");
        }
        if (items.isEmpty()) {
            throw new BusinessException("error.agent.action.noselection");
        }
        return items;
    }

    private void record(ActionTokenService.PendingAction pending, Long userId,
                        String payloadJson, String resultJson, String safetyDecision,
                        String status) {
        try {
            AgentActionLog entry = new AgentActionLog();
            entry.setUserId(userId);
            entry.setSessionId(pending.sessionId());
            entry.setTokenPrefix(pending.token().substring(0, 8));
            entry.setAction(pending.action());
            entry.setPayloadJson(payloadJson);
            entry.setResultJson(resultJson);
            entry.setSafetyDecision(safetyDecision);
            entry.setStatus(status);
            actionLogMapper.insert(entry);
        } catch (Exception e) {
            log.warn("action log write failed for token {}: {}",
                    pending.token().substring(0, 8), e.getMessage());
        }
    }

    /** update the session pack so the next orchestrator turn sees the outcome */
    private void settle(ActionTokenService.PendingAction pending, Long userId,
                        String outcome, Map<String, Object> result) {
        if (pending.sessionId() == null) {
            return;
        }
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("action", pending.action());
        entry.put("outcome", outcome);
        if (result != null && result.get("order") instanceof com.example.weborder.vo.OrderVO order) {
            // compact: the context pack is model-facing, keep it small
            entry.put("orderId", order.getId());
            entry.put("orderNo", order.getOrderNo());
            entry.put("totalAmount", order.getTotalAmount());
        }
        if (result != null && result.get("productIds") != null) {
            entry.put("productIds", result.get("productIds"));
        }
        sessionService.settlePendingAction(userId, pending.sessionId(),
                pending.token(), entry);
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }
}
