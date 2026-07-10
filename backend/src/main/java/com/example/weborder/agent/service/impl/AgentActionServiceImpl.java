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
    private final com.example.weborder.mapper.AddressMapper addressMapper;
    private final ObjectMapper mapper;

    @Override
    public Map<String, Object> confirm(Long userId, String token, List<Long> selectedProductIds,
                                       Long addressId) {
        // validate WITHOUT consuming: an invalid selection, a bad address or a
        // safety DENY must keep the card alive so the user can adjust and retry
        ActionTokenService.PendingAction pending = actionTokens.peek(token, userId);
        ObjectNode payload;
        try {
            payload = (ObjectNode) mapper.readTree(pending.payloadJson());
        } catch (Exception e) {
            throw new BusinessException("error.agent.action.notfound");
        }
        List<JsonNode> items = selectItems(payload, selectedProductIds);
        if (addressId != null && "CREATE_ORDER".equals(pending.action())) {
            requireOwnAddress(userId, addressId);
            payload.put("addressId", addressId); // the user's choice on the card
        }
        RiskLevel risk = "ADD_TO_CART".equals(pending.action())
                ? RiskLevel.MEDIUM : RiskLevel.HIGH;

        // safety re-check of the final (possibly adjusted) selection
        ObjectNode finalPayload = payload.deepCopy();
        ArrayNode finalItems = finalPayload.putArray("items");
        items.forEach(finalItems::add);
        SafetyPolicyEngine.SafetyDecision safety =
                safetyEngine.reviewConfirmation(userId, pending.action(), finalPayload, risk);
        if (safety.denied()) {
            record(pending, userId, finalPayload.toString(), null, decisionLabel(safety), "DENIED");
            throw new BusinessException(403, "error.agent.action.denied");
        }

        // point of no return: consume atomically (blocks concurrent double-click)
        actionTokens.consume(token, userId);
        Map<String, Object> result;
        try {
            result = switch (pending.action()) {
                case "ADD_TO_CART" -> executor.addToCart(userId, items);
                case "CREATE_ORDER" -> executor.createOrder(userId,
                        requireId(payload, "addressId"), items);
                case "PAY_ORDER" -> executor.payOrder(userId,
                        requireId(payload, "orderId"));
                default -> throw new BusinessException("error.agent.action.notfound");
            };
        } catch (BusinessException e) {
            record(pending, userId, finalPayload.toString(), null, decisionLabel(safety), "FAILED");
            throw e;
        }
        record(pending, userId, finalPayload.toString(), toJson(result),
                decisionLabel(safety), "EXECUTED");
        settle(pending, userId, "confirmed", result);

        // a created order still needs payment: chain a prepared payment card
        // (its confirm runs the same safety re-review + one-time token gate);
        // best-effort — the order is already placed, so a card problem must
        // not fail the confirm (the user can still say "pay my order")
        if ("CREATE_ORDER".equals(pending.action())
                && result.get("order") instanceof com.example.weborder.vo.OrderVO order) {
            try {
                Map<String, Object> followUp = preparePaymentCard(userId,
                        pending.sessionId(), order);
                Map<String, Object> withFollowUp = new LinkedHashMap<>(result);
                withFollowUp.put("followUp", followUp);
                return withFollowUp;
            } catch (Exception e) {
                log.warn("payment follow-up card failed for order {}: {}",
                        order.getId(), e.toString());
            }
        }
        return result;
    }

    /** the card's address choice must be the user's own (no existence leak) */
    private void requireOwnAddress(Long userId, Long addressId) {
        com.example.weborder.entity.Address address = addressMapper.selectById(addressId);
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BusinessException("error.address.notfound");
        }
    }

    /** e.g. "ALLOW:MOCK_CONFIRM_OK" — decision plus reason for the audit trail */
    private String decisionLabel(SafetyPolicyEngine.SafetyDecision safety) {
        String label = safety.decision() + ":" + safety.reasonCode();
        // reason codes come from model output — clamp to the column width
        return label.length() <= 60 ? label : label.substring(0, 60);
    }

    /** defensive payload read: a malformed pending payload must 4xx, not NPE */
    private long requireId(ObjectNode payload, String field) {
        long id = payload.path(field).asLong(0);
        if (id <= 0) {
            throw new BusinessException("error.agent.action.notfound");
        }
        return id;
    }

    /** mint the PAY_ORDER card for a freshly created order and keep it pending */
    private Map<String, Object> preparePaymentCard(Long userId, Long sessionId,
                                                   com.example.weborder.vo.OrderVO order) {
        ObjectNode payload = mapper.createObjectNode();
        payload.put("orderId", order.getId());
        ActionTokenService.PendingAction pending = actionTokens.mint(
                userId, sessionId, "PAY_ORDER", payload.toString());
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("type", "PAYMENT_CONFIRM");
        card.put("action", "PAY_ORDER");
        card.put("token", pending.token());
        card.put("orderId", order.getId());
        card.put("orderNo", order.getOrderNo());
        card.put("totalAmount", order.getTotalAmount());
        card.put("expiresInSeconds", ActionTokenService.TTL_SECONDS);
        if (sessionId != null) {
            sessionService.addPendingAction(userId, sessionId, card);
        }
        return card;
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
        if (!payload.has("items")) {
            return List.of(); // item-less action (PAY_ORDER): nothing to select
        }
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
