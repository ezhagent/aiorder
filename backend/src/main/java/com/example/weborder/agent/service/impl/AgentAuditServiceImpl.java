package com.example.weborder.agent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.agent.runtime.ActionTokenService;
import com.example.weborder.agent.runtime.SafetyPolicyEngine;
import com.example.weborder.agent.service.AgentAuditService;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.entity.AgentActionLog;
import com.example.weborder.entity.AgentAuditAlert;
import com.example.weborder.entity.AgentAuditRun;
import com.example.weborder.entity.Cart;
import com.example.weborder.entity.Order;
import com.example.weborder.entity.OrderItem;
import com.example.weborder.entity.Product;
import com.example.weborder.enums.OrderStatus;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.AgentActionLogMapper;
import com.example.weborder.mapper.AgentAuditAlertMapper;
import com.example.weborder.mapper.AgentAuditRunMapper;
import com.example.weborder.mapper.CartMapper;
import com.example.weborder.mapper.OrderItemMapper;
import com.example.weborder.mapper.OrderMapper;
import com.example.weborder.mapper.ProductMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deterministic audit checks + the gated repair loop:
 *
 *   scheduled sweep → discrepancy → OPEN alert (with machine-readable fix)
 *   → admin reviews on the Audit page → prepare (re-verify + SAFETY_GUARDIAN
 *   review + one-time token) → admin confirms → re-verify + transactional
 *   repair via mappers → alert REPAIRED + agent_action_log row.
 *
 * Checks are pure SQL comparisons — no model decides what is broken.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentAuditServiceImpl implements AgentAuditService {

    private static final List<OrderStatus> PAID_STATUSES = List.of(
            OrderStatus.PENDING_SHIPMENT, OrderStatus.SHIPPED, OrderStatus.COMPLETED);
    private static final int RECENT_ORDERS = 200;
    private static final int RECENT_ACTION_LOGS = 100;

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CartMapper cartMapper;
    private final ProductMapper productMapper;
    private final AgentActionLogMapper actionLogMapper;
    private final AgentAuditRunMapper auditRunMapper;
    private final AgentAuditAlertMapper alertMapper;
    private final SafetyPolicyEngine safetyEngine;
    private final ActionTokenService actionTokens;
    private final ObjectMapper mapper;

    /** one discrepancy, as produced by a check */
    private record Finding(String checkName, String severity, String entityType, Long entityId,
                           ObjectNode expected, ObjectNode actual, ObjectNode proposedFix) {
    }

    // ---------------------------------------------------------------- sweeps

    @Scheduled(initialDelayString = "${mall.agent.audit-initial-delay-ms:120000}",
            fixedDelayString = "${mall.agent.audit-interval-ms:300000}")
    public void scheduledAudit() {
        try {
            runAudit("SCHEDULE");
        } catch (Exception e) {
            log.warn("scheduled audit sweep failed: {}", e.getMessage());
        }
    }

    @Override
    public synchronized AgentAuditRun runAudit(String triggeredBy) {
        AgentAuditRun run = new AgentAuditRun();
        run.setTriggeredBy(triggeredBy);
        run.setStartedAt(LocalDateTime.now());

        // auto-close OPEN alerts whose discrepancy has meanwhile disappeared
        int autoResolved = 0;
        for (AgentAuditAlert alert : alertMapper.selectList(
                new LambdaQueryWrapper<AgentAuditAlert>()
                        .eq(AgentAuditAlert::getStatus, "OPEN"))) {
            if (verify(alert) == null) {
                markStale(alert, "auto-resolved: data is consistent again");
                autoResolved++;
            }
        }

        List<Finding> findings = new ArrayList<>();
        Map<String, Integer> checked = new LinkedHashMap<>();
        checked.put("order_totals", sweepOrders(findings));
        checked.put("order_item_subtotals", sweepOrderItems(findings));
        checked.put("cart_rows", sweepCarts(findings));
        checked.put("agent_actions", sweepActionLogs(findings));
        checked.put("sales_counters", sweepSalesCounters(findings));

        int opened = 0;
        for (Finding finding : findings) {
            if (openAlertExists(finding)) {
                continue;
            }
            AgentAuditAlert alert = new AgentAuditAlert();
            alert.setCheckName(finding.checkName());
            alert.setSeverity(finding.severity());
            alert.setEntityType(finding.entityType());
            alert.setEntityId(finding.entityId());
            alert.setExpectedJson(finding.expected().toString());
            alert.setActualJson(finding.actual().toString());
            alert.setProposedFixJson(finding.proposedFix() == null
                    ? null : finding.proposedFix().toString());
            alert.setStatus("OPEN");
            alertMapper.insert(alert);
            opened++;
        }

        run.setChecksRun(checked.size());
        run.setEntitiesChecked(checked.values().stream().mapToInt(Integer::intValue).sum());
        run.setFindings(opened);
        ObjectNode detail = mapper.createObjectNode();
        checked.forEach(detail::put);
        detail.put("autoResolved", autoResolved);
        run.setDetailJson(detail.toString());
        run.setFinishedAt(LocalDateTime.now());
        auditRunMapper.insert(run);

        // alerts created by this sweep get back-linked for the admin page
        if (opened > 0) {
            alertMapper.selectList(new LambdaQueryWrapper<AgentAuditAlert>()
                            .eq(AgentAuditAlert::getStatus, "OPEN")
                            .isNull(AgentAuditAlert::getAuditRunId))
                    .forEach(a -> {
                        a.setAuditRunId(run.getId());
                        alertMapper.updateById(a);
                    });
        }
        return run;
    }

    // ---------------------------------------------------------------- checks
    // each sweep delegates to a per-entity finding function that is reused by
    // verify(alert), so "is it still broken?" is always the same code path

    private int sweepOrders(List<Finding> findings) {
        List<Order> orders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .orderByDesc(Order::getId).last("LIMIT " + RECENT_ORDERS));
        for (Order order : orders) {
            Finding finding = findingForOrder(order);
            if (finding != null) {
                findings.add(finding);
            }
        }
        return orders.size();
    }

    private Finding findingForOrder(Order order) {
        if (order == null) {
            return null;
        }
        BigDecimal itemSum = itemsOf(order.getId()).stream()
                .map(OrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (itemSum.compareTo(order.getTotalAmount()) == 0) {
            return null;
        }
        ObjectNode expected = mapper.createObjectNode();
        expected.put("totalAmount", itemSum);
        expected.put("source", "SUM(order_item.subtotal)");
        ObjectNode actual = mapper.createObjectNode();
        actual.put("totalAmount", order.getTotalAmount());
        actual.put("orderNo", order.getOrderNo());
        ObjectNode fix = mapper.createObjectNode();
        fix.put("type", "RECOMPUTE_ORDER_TOTAL");
        fix.put("setTotalAmount", itemSum);
        return new Finding("order_total_mismatch", "HIGH", "ORDER", order.getId(),
                expected, actual, fix);
    }

    private int sweepOrderItems(List<Finding> findings) {
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .orderByDesc(OrderItem::getId).last("LIMIT 500"));
        for (OrderItem item : items) {
            Finding finding = findingForOrderItem(item);
            if (finding != null) {
                findings.add(finding);
            }
        }
        return items.size();
    }

    private Finding findingForOrderItem(OrderItem item) {
        if (item == null) {
            return null;
        }
        BigDecimal expectedSubtotal = item.getProductPrice()
                .multiply(BigDecimal.valueOf(item.getQuantity()));
        if (expectedSubtotal.compareTo(item.getSubtotal()) == 0) {
            return null;
        }
        ObjectNode expected = mapper.createObjectNode();
        expected.put("subtotal", expectedSubtotal);
        expected.put("source", "product_price * quantity");
        ObjectNode actual = mapper.createObjectNode();
        actual.put("subtotal", item.getSubtotal());
        actual.put("orderId", item.getOrderId());
        actual.put("productName", item.getProductName());
        ObjectNode fix = mapper.createObjectNode();
        fix.put("type", "RECOMPUTE_ITEM_SUBTOTAL");
        fix.put("setSubtotal", expectedSubtotal);
        fix.put("thenRecomputeOrderTotal", true);
        return new Finding("order_item_subtotal_mismatch", "HIGH", "ORDER_ITEM", item.getId(),
                expected, actual, fix);
    }

    private int sweepCarts(List<Finding> findings) {
        List<Cart> carts = cartMapper.selectList(null);
        for (Cart cart : carts) {
            Finding finding = findingForCart(cart);
            if (finding != null) {
                findings.add(finding);
            }
        }
        return carts.size();
    }

    private Finding findingForCart(Cart cart) {
        if (cart == null) {
            return null;
        }
        Product product = productMapper.selectById(cart.getProductId());
        if (product == null || product.getStatus() != ProductStatus.ON_SALE) {
            ObjectNode expected = mapper.createObjectNode();
            expected.put("productStatus", "ON_SALE");
            ObjectNode actual = mapper.createObjectNode();
            actual.put("productId", cart.getProductId());
            actual.put("productStatus", product == null ? "MISSING" : "OFF_SHELF");
            actual.put("userId", cart.getUserId());
            ObjectNode fix = mapper.createObjectNode();
            fix.put("type", "REMOVE_CART_ROW");
            return new Finding("cart_orphan", "LOW", "CART", cart.getId(),
                    expected, actual, fix);
        }
        if (cart.getQuantity() > product.getStock()) {
            ObjectNode expected = mapper.createObjectNode();
            expected.put("quantityAtMost", product.getStock());
            ObjectNode actual = mapper.createObjectNode();
            actual.put("quantity", cart.getQuantity());
            actual.put("stock", product.getStock());
            actual.put("productName", product.getName());
            ObjectNode fix = mapper.createObjectNode();
            fix.put("type", "CLAMP_CART_QUANTITY");
            fix.put("setQuantity", product.getStock());
            return new Finding("cart_over_stock", "MEDIUM", "CART", cart.getId(),
                    expected, actual, fix);
        }
        return null;
    }

    private int sweepActionLogs(List<Finding> findings) {
        List<AgentActionLog> logs = actionLogMapper.selectList(
                new LambdaQueryWrapper<AgentActionLog>()
                        .eq(AgentActionLog::getStatus, "EXECUTED")
                        .eq(AgentActionLog::getAction, "CREATE_ORDER")
                        .orderByDesc(AgentActionLog::getId)
                        .last("LIMIT " + RECENT_ACTION_LOGS));
        for (AgentActionLog entry : logs) {
            Finding finding = findingForActionLog(entry);
            if (finding != null) {
                findings.add(finding);
            }
        }
        return logs.size();
    }

    /** an EXECUTED checkout must have left a real order row behind */
    private Finding findingForActionLog(AgentActionLog entry) {
        if (entry == null) {
            return null;
        }
        long orderId;
        try {
            orderId = mapper.readTree(entry.getResultJson()).path("order").path("id").asLong();
        } catch (Exception e) {
            return null; // unreadable result — nothing to verify against
        }
        if (orderId <= 0 || orderMapper.selectById(orderId) != null) {
            return null;
        }
        ObjectNode expected = mapper.createObjectNode();
        expected.put("orderId", orderId);
        expected.put("source", "agent_action_log.result_json");
        ObjectNode actual = mapper.createObjectNode();
        actual.put("orderExists", false);
        actual.put("userId", entry.getUserId());
        // no automatic fix: a vanished order needs a human decision
        return new Finding("agent_order_missing", "HIGH", "ACTION_LOG", entry.getId(),
                expected, actual, null);
    }

    private int sweepSalesCounters(List<Finding> findings) {
        List<Product> products = productMapper.selectList(null);
        for (Product product : products) {
            Finding finding = findingForProductSales(product);
            if (finding != null) {
                findings.add(finding);
            }
        }
        return products.size();
    }

    /** sales counter may run ahead of real paid sales, but never behind */
    private Finding findingForProductSales(Product product) {
        if (product == null) {
            return null;
        }
        int paidSold = paidSoldQuantity(product.getId());
        if (product.getSales() >= paidSold) {
            return null;
        }
        ObjectNode expected = mapper.createObjectNode();
        expected.put("salesAtLeast", paidSold);
        expected.put("source", "SUM(order_item.quantity) over paid orders");
        ObjectNode actual = mapper.createObjectNode();
        actual.put("sales", product.getSales());
        actual.put("productName", product.getName());
        ObjectNode fix = mapper.createObjectNode();
        fix.put("type", "SET_SALES");
        fix.put("setSales", paidSold);
        return new Finding("sales_undercount", "MEDIUM", "PRODUCT", product.getId(),
                expected, actual, fix);
    }

    private int paidSoldQuantity(Long productId) {
        List<Order> paidOrders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .in(Order::getStatus, PAID_STATUSES)
                .select(Order::getId));
        if (paidOrders.isEmpty()) {
            return 0;
        }
        return orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getProductId, productId)
                        .in(OrderItem::getOrderId, paidOrders.stream().map(Order::getId).toList()))
                .stream().mapToInt(OrderItem::getQuantity).sum();
    }

    // ------------------------------------------------------------- verify

    /** recompute the finding behind an alert; null = data is consistent now */
    private Finding verify(AgentAuditAlert alert) {
        return switch (alert.getCheckName()) {
            case "order_total_mismatch" ->
                    findingForOrder(orderMapper.selectById(alert.getEntityId()));
            case "order_item_subtotal_mismatch" ->
                    findingForOrderItem(orderItemMapper.selectById(alert.getEntityId()));
            case "cart_orphan", "cart_over_stock" -> {
                Finding f = findingForCart(cartMapper.selectById(alert.getEntityId()));
                yield f != null && f.checkName().equals(alert.getCheckName()) ? f : null;
            }
            case "agent_order_missing" ->
                    findingForActionLog(actionLogMapper.selectById(alert.getEntityId()));
            case "sales_undercount" ->
                    findingForProductSales(productMapper.selectById(alert.getEntityId()));
            default -> null;
        };
    }

    // ------------------------------------------------------------- repairs

    @Override
    public Map<String, Object> prepareRepair(Long adminId, Long alertId) {
        AgentAuditAlert alert = getAlert(alertId);
        requireOpen(alert);
        Finding current = verify(alert);
        if (current == null) {
            markStale(alert, "verified consistent at repair time");
            throw new BusinessException("error.agent.audit.stale");
        }
        if (current.proposedFix() == null) {
            throw new BusinessException("error.agent.audit.norepair");
        }
        // refresh the alert with the current numbers the admin will confirm
        alert.setExpectedJson(current.expected().toString());
        alert.setActualJson(current.actual().toString());
        alert.setProposedFixJson(current.proposedFix().toString());

        // safety-gate loop: the guardian reviews the concrete repair payload
        ObjectNode payload = mapper.createObjectNode();
        payload.put("alertId", alert.getId());
        payload.put("checkName", alert.getCheckName());
        payload.put("entityType", alert.getEntityType());
        payload.put("entityId", alert.getEntityId());
        payload.set("expected", current.expected());
        payload.set("actual", current.actual());
        payload.set("proposedFix", current.proposedFix());
        SafetyPolicyEngine.SafetyDecision safety = safetyEngine.reviewConfirmation(
                adminId, "REPAIR_" + alert.getCheckName().toUpperCase(), payload,
                RiskLevel.HIGH);
        String label = safety.decision() + ":" + safety.reasonCode();
        // reason codes come from model output — clamp to the column width
        alert.setSafetyDecision(label.length() <= 60 ? label : label.substring(0, 60));
        alertMapper.updateById(alert);
        if (safety.denied()) {
            throw new BusinessException(403, "error.agent.action.denied");
        }

        ObjectNode tokenPayload = mapper.createObjectNode();
        tokenPayload.put("alertId", alert.getId());
        ActionTokenService.PendingAction pending = actionTokens.mint(
                adminId, null, "REPAIR_ALERT", tokenPayload.toString());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", pending.token());
        result.put("expiresInSeconds", ActionTokenService.TTL_SECONDS);
        result.put("safetyDecision", alert.getSafetyDecision());
        result.put("alert", alert);
        return result;
    }

    @Override
    @Transactional
    public Map<String, Object> executeRepair(Long adminId, Long alertId, String token) {
        ActionTokenService.PendingAction pending = actionTokens.consume(token, adminId);
        long boundAlertId;
        try {
            boundAlertId = mapper.readTree(pending.payloadJson()).path("alertId").asLong();
        } catch (Exception e) {
            throw new BusinessException("error.agent.action.notfound");
        }
        if (!"REPAIR_ALERT".equals(pending.action()) || boundAlertId != alertId) {
            throw new BusinessException("error.agent.action.notfound");
        }
        AgentAuditAlert alert = getAlert(alertId);
        requireOpen(alert);
        Finding current = verify(alert);
        if (current == null) {
            markStale(alert, "verified consistent at execute time");
            throw new BusinessException("error.agent.audit.stale");
        }

        ObjectNode resolution = applyFix(current);
        alert.setStatus("REPAIRED");
        alert.setResolvedBy(adminId);
        alert.setResolutionJson(resolution.toString());
        alert.setResolveTime(LocalDateTime.now());
        alertMapper.updateById(alert);

        AgentActionLog entry = new AgentActionLog();
        entry.setUserId(adminId);
        entry.setTokenPrefix(pending.token().substring(0, 8));
        entry.setAction("REPAIR_" + alert.getCheckName().toUpperCase());
        entry.setPayloadJson(alert.getProposedFixJson());
        entry.setResultJson(resolution.toString());
        entry.setSafetyDecision(alert.getSafetyDecision());
        entry.setStatus("EXECUTED");
        actionLogMapper.insert(entry);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("alert", alert);
        result.put("resolution", mapper.convertValue(resolution, Map.class));
        return result;
    }

    /** the deterministic mutations; every branch re-reads before writing */
    private ObjectNode applyFix(Finding finding) {
        ObjectNode resolution = mapper.createObjectNode();
        resolution.put("fixType", finding.proposedFix().path("type").asText());
        switch (finding.proposedFix().path("type").asText()) {
            case "RECOMPUTE_ORDER_TOTAL" -> {
                Order order = orderMapper.selectById(finding.entityId());
                BigDecimal target = finding.proposedFix().get("setTotalAmount").decimalValue();
                resolution.put("before", order.getTotalAmount());
                order.setTotalAmount(target);
                orderMapper.updateById(order);
                resolution.put("after", target);
            }
            case "RECOMPUTE_ITEM_SUBTOTAL" -> {
                OrderItem item = orderItemMapper.selectById(finding.entityId());
                BigDecimal target = finding.proposedFix().get("setSubtotal").decimalValue();
                resolution.put("before", item.getSubtotal());
                item.setSubtotal(target);
                orderItemMapper.updateById(item);
                resolution.put("after", target);
                // cascade: keep the parent order total consistent with items
                Order order = orderMapper.selectById(item.getOrderId());
                if (order != null) {
                    BigDecimal sum = itemsOf(order.getId()).stream()
                            .map(OrderItem::getSubtotal)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    order.setTotalAmount(sum);
                    orderMapper.updateById(order);
                    resolution.put("orderTotalAfter", sum);
                }
            }
            case "REMOVE_CART_ROW" -> {
                cartMapper.deleteById(finding.entityId());
                resolution.put("removedCartId", finding.entityId());
            }
            case "CLAMP_CART_QUANTITY" -> {
                Cart cart = cartMapper.selectById(finding.entityId());
                int target = finding.proposedFix().get("setQuantity").asInt();
                resolution.put("before", cart.getQuantity());
                if (target <= 0) {
                    cartMapper.deleteById(cart.getId());
                    resolution.put("removedCartId", cart.getId());
                } else {
                    cart.setQuantity(target);
                    cartMapper.updateById(cart);
                    resolution.put("after", target);
                }
            }
            case "SET_SALES" -> {
                Product product = productMapper.selectById(finding.entityId());
                int target = finding.proposedFix().get("setSales").asInt();
                resolution.put("before", product.getSales());
                product.setSales(target);
                productMapper.updateById(product);
                resolution.put("after", target);
            }
            default -> throw new BusinessException("error.agent.audit.norepair");
        }
        return resolution;
    }

    // ------------------------------------------------------------- queries

    @Override
    public Map<String, Object> summary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("openAlerts", alertMapper.selectCount(
                new LambdaQueryWrapper<AgentAuditAlert>()
                        .eq(AgentAuditAlert::getStatus, "OPEN")));
        for (String severity : List.of("HIGH", "MEDIUM", "LOW")) {
            summary.put("open" + severity, alertMapper.selectCount(
                    new LambdaQueryWrapper<AgentAuditAlert>()
                            .eq(AgentAuditAlert::getStatus, "OPEN")
                            .eq(AgentAuditAlert::getSeverity, severity)));
        }
        AgentAuditRun lastRun = auditRunMapper.selectList(
                        new LambdaQueryWrapper<AgentAuditRun>()
                                .orderByDesc(AgentAuditRun::getId).last("LIMIT 1"))
                .stream().findFirst().orElse(null);
        summary.put("lastRun", lastRun);
        return summary;
    }

    @Override
    public Page<AgentAuditRun> runs(int page, int size) {
        return auditRunMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<AgentAuditRun>().orderByDesc(AgentAuditRun::getId));
    }

    @Override
    public Page<AgentAuditAlert> alerts(int page, int size, String status) {
        return alertMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<AgentAuditAlert>()
                        .eq(status != null && !status.isBlank(),
                                AgentAuditAlert::getStatus, status)
                        .orderByDesc(AgentAuditAlert::getId));
    }

    @Override
    public void dismiss(Long adminId, Long alertId) {
        AgentAuditAlert alert = getAlert(alertId);
        requireOpen(alert);
        alert.setStatus("DISMISSED");
        alert.setResolvedBy(adminId);
        alert.setResolveTime(LocalDateTime.now());
        alertMapper.updateById(alert);
    }

    // ------------------------------------------------------------- helpers

    private List<OrderItem> itemsOf(Long orderId) {
        return orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId));
    }

    private boolean openAlertExists(Finding finding) {
        return alertMapper.selectCount(new LambdaQueryWrapper<AgentAuditAlert>()
                .eq(AgentAuditAlert::getStatus, "OPEN")
                .eq(AgentAuditAlert::getCheckName, finding.checkName())
                .eq(AgentAuditAlert::getEntityType, finding.entityType())
                .eq(AgentAuditAlert::getEntityId, finding.entityId())) > 0;
    }

    private AgentAuditAlert getAlert(Long alertId) {
        AgentAuditAlert alert = alertMapper.selectById(alertId);
        if (alert == null) {
            throw new BusinessException("error.agent.audit.notfound");
        }
        return alert;
    }

    private void requireOpen(AgentAuditAlert alert) {
        if (!"OPEN".equals(alert.getStatus())) {
            throw new BusinessException("error.agent.audit.closed");
        }
    }

    private void markStale(AgentAuditAlert alert, String note) {
        alert.setStatus("STALE");
        ObjectNode resolution = mapper.createObjectNode();
        resolution.put("note", note);
        alert.setResolutionJson(resolution.toString());
        alert.setResolveTime(LocalDateTime.now());
        alertMapper.updateById(alert);
    }
}
