package com.example.weborder.agent.runtime;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.gateway.ChatMessage;
import com.example.weborder.agent.gateway.ChatResult;
import com.example.weborder.agent.gateway.ModelGateway;
import com.example.weborder.agent.gateway.ModelGatewayException;
import com.example.weborder.agent.gateway.ToolCallData;
import com.example.weborder.agent.service.AgentSessionService;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.agent.tool.ToolArgValidator;
import com.example.weborder.agent.tool.ToolException;
import com.example.weborder.agent.tool.ToolRegistry;
import com.example.weborder.entity.AgentMessage;
import com.example.weborder.entity.AgentSession;
import com.example.weborder.entity.Order;
import com.example.weborder.entity.Product;
import com.example.weborder.enums.OrderStatus;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.mapper.OrderMapper;
import com.example.weborder.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * The run loop: orchestrator model → gated tool execution → response →
 * hydration. Deterministic recovery + keyword-search fallback guarantee the
 * user always receives a terminal, useful response.
 * See docs/agent/agent-runtime-design.md and model-loop-state-machine.md.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentOrchestrator {

    private static final Pattern PRICE_HINT = Pattern.compile(
            "(?:under|below|less than|within|max|budget|预算|以内|以下|以内で)\\D{0,6}(\\d{2,7})"
                    + "|(\\d{2,7})\\s*(?:元|块|円)?\\s*(?:以内|以下|以内で)",
            Pattern.CASE_INSENSITIVE);
    private static final Set<String> STOPWORDS = Set.of(
            "the", "and", "for", "with", "under", "need", "want", "have", "this", "that",
            "please", "help", "find", "looking", "budget", "about", "than", "less", "good",
            "best", "some", "one", "buy", "get", "would", "like", "recommend");

    private final ModelSlotResolver slotResolver;
    private final ModelGateway gateway;
    private final PromptManager promptManager;
    private final ToolRegistry toolRegistry;
    private final ToolArgValidator argValidator;
    private final SafetyPolicyEngine safetyEngine;
    private final RecoveryManager recoveryManager;
    private final TraceService traceService;
    private final UiProtocolAssembler uiAssembler;
    private final AgentSessionService sessionService;
    private final AgentRunRegistry runRegistry;
    private final ActionTokenService actionTokens;
    private final JsonSupport jsonSupport;
    private final MessageSource messageSource;
    private final ProductMapper productMapper;
    private final OrderMapper orderMapper;
    private final ObjectMapper mapper;

    public void execute(AgentRun run) {
        AgentSession session = null;
        ContextPack pack = null;
        try {
            run.emit("RUN_STARTED", Map.of("runId", run.getRunId()));
            session = sessionService.getOwn(run.getUserId(), run.getSessionId());
            pack = sessionService.loadPack(session);
            pack.setResponseLanguage(run.getResponseLanguage());
            var orch = slotResolver.resolve("ORCHESTRATOR");
            if (orch.isEmpty()) {
                fallback(run, session, pack, "agent.fallback.degraded");
                return;
            }
            runLoop(run, session, pack, orch.get());
        } catch (Exception e) {
            log.warn("run {} failed: {}", run.getRunId(), e.toString());
            try {
                if (session == null) {
                    session = sessionService.getOwn(run.getUserId(), run.getSessionId());
                }
                if (pack == null) {
                    pack = sessionService.loadPack(session);
                }
                fallback(run, session, pack, "agent.fallback.message");
            } catch (Exception inner) {
                log.error("run {}: fallback also failed", run.getRunId(), inner);
                run.emit("RUN_FAILED", Map.of("message",
                        msg("error.agent.failed", run)));
            }
        } finally {
            runRegistry.finish(run);
        }
    }

    // ---- main loop ----

    private void runLoop(AgentRun run, AgentSession session, ContextPack pack,
                         ModelSlotResolver.ResolvedSlot orch) {
        AgentToolContext ctx = new AgentToolContext(run.getUserId(), run.getSessionId(),
                run.getResponseLanguage(), pack);
        Set<Long> seenIds = new LinkedHashSet<>(pack.getPinnedProductIds());
        seenIds.addAll(pack.getCandidateProductIds());
        Set<String> seenUrls = new LinkedHashSet<>();
        List<ChatMessage> messages = buildMessages(run, session, pack, orch);
        List<ObjectNode> toolSchemas = toolRegistry.openAiSchemas();

        ChatResult result;
        Map<String, Integer> callCounts = new LinkedHashMap<>();
        while (true) {
            run.checkBudget();
            run.emit("MODEL_THINKING", status("agent.status.thinking", run));
            result = callModel(run, orch, toolSchemas, messages);
            if (!result.hasToolCalls()) {
                break;
            }
            run.getIterations().incrementAndGet();
            normalizeCallIds(result.getToolCalls());
            messages.add(ChatMessage.assistantToolCalls(result.getToolCalls()));
            for (ToolCallData call : result.getToolCalls()) {
                run.checkBudget();
                run.getToolCalls().incrementAndGet();
                run.emit("TOOL_PROPOSED", Map.of("tool", call.getName(),
                        "status", msg("agent.status.searching", run)));
                // loop breaker: a model stuck re-issuing the same call gets an
                // explicit error result instead of burning the whole budget
                String callKey = call.getName() + "|" + call.getArgumentsJson();
                int repeats = callCounts.merge(callKey, 1, Integer::sum);
                String toolResult;
                if (repeats > 2) {
                    toolResult = errorJson("this exact tool call already ran " + (repeats - 1)
                            + " times in this run; use the results you already have "
                            + "or give your final answer now");
                } else {
                    toolResult = executeGated(run, ctx, call, seenIds, seenUrls);
                }
                messages.add(ChatMessage.tool(call.getId(), toolResult));
            }
        }

        run.emit("RESPONSE_GENERATING", status("agent.status.preparing", run));
        ObjectNode parsed = jsonSupport.extractObject(result.getContent());
        if (invalidFinal(parsed)) {
            // reprompt_strict_json: one constrained retry
            if (run.getRecoveries().incrementAndGet() <= AgentRun.MAX_RECOVERIES) {
                trace(run, TraceService.Step.builder()
                        .modelSlot("ORCHESTRATOR").modelName(orch.slot().getModelName())
                        .errorType(AgentErrorType.MODEL_BAD_OUTPUT.name())
                        .recoverySkill("reprompt_strict_json").retryCount(1).success(false));
                messages.add(ChatMessage.assistant(result.getContent() == null
                        ? "" : result.getContent()));
                messages.add(ChatMessage.user("Output ONLY the JSON object in the required "
                        + "format, with no markdown fence and no extra text."));
                try {
                    result = callModel(run, orch, null, messages);
                    parsed = jsonSupport.extractObject(result.getContent());
                } catch (ModelGatewayException e) {
                    parsed = null;
                }
            }
        }
        if (invalidFinal(parsed)) {
            // finalize_with_partial: synthesize a response from what we have
            parsed = synthesize(run, result, seenIds);
        }
        finalize(run, session, pack, ctx, parsed, seenIds, seenUrls,
                orch.slot().getModelName());
    }

    private void finalize(AgentRun run, AgentSession session, ContextPack pack,
                          AgentToolContext ctx, ObjectNode parsed, Set<Long> seenIds,
                          Set<String> seenUrls, String modelName) {
        String message = parsed.path("message").asText(msg("agent.fallback.message", run));

        // merge model-declared constraints/rejections into the pack
        boolean intentShift = parsed.path("intentShift").asBoolean(false);
        if (intentShift) {
            pack.setCandidateProductIds(new ArrayList<>());
            pack.setActiveConstraints(new LinkedHashMap<>());
        }
        JsonNode constraints = parsed.path("constraints");
        if (constraints.isObject()) {
            List<Long> rejected = new ArrayList<>(pack.getRejectedProductIds());
            for (JsonNode id : constraints.path("rejectedProductIds")) {
                if (!rejected.contains(id.asLong())) {
                    rejected.add(id.asLong());
                }
            }
            pack.setRejectedProductIds(rejected);
            ((ObjectNode) constraints).remove("rejectedProductIds");
            pack.setActiveConstraints(mapper.convertValue(constraints, Map.class));
        }

        Set<Long> allowed = new HashSet<>(seenIds);
        allowed.addAll(pack.getPinnedProductIds());
        // sticky workspace ("toggle" semantics): grid and comparison persist
        // until the model plans a replacement or signals intentShift
        ObjectNode workspacePlan = mergeWorkspace(pack.getLastUiPlan(),
                parsed.path("uiPlan"), intentShift);
        ArrayNode components = uiAssembler.hydrate(workspacePlan, allowed, seenUrls,
                run.getActionResults(), ctx);

        // pending confirmations: a fresh proposal supersedes (cancels) older
        // pending ones of the same action; the rest carry forward so the user
        // can keep talking and confirm later
        Set<String> newActions = new HashSet<>();
        for (JsonNode a : run.getActionResults()) {
            if (a.hasNonNull("token")) {
                newActions.add(a.path("action").asText(a.path("type").asText()));
            }
        }
        List<Map<String, Object>> pendingComponents = new ArrayList<>();
        for (Map<String, Object> prev : pack.getPendingActions()) {
            String token = (String) prev.get("token");
            String action = String.valueOf(prev.getOrDefault("action", prev.get("type")));
            if (newActions.contains(action)) {
                try {
                    actionTokens.cancel(token, run.getUserId());
                } catch (Exception ignored) {
                    // token already gone — nothing to cancel
                }
                continue;
            }
            if (actionTokens.isActive(token)) {
                pendingComponents.add(prev);
                components.add(mapper.<JsonNode>valueToTree(prev)); // keep card visible
            }
        }
        for (JsonNode a : run.getActionResults()) {
            if (a.hasNonNull("token")) {
                pendingComponents.add(mapper.convertValue(a, Map.class));
            }
        }

        // candidates follow what is actually displayed
        List<Long> displayed = collectDisplayedIds(components);
        if (!displayed.isEmpty()) {
            pack.setCandidateProductIds(displayed);
        }
        pack.setLastUiPlan(workspacePlan.path("components").isEmpty() ? null : workspacePlan);
        pack.setPendingActions(pendingComponents);
        pack.setResponseLanguage(parsed.path("responseLanguage")
                .asText(run.getResponseLanguage()));

        summarizeIfNeeded(run, session, pack);
        AgentMessage saved = sessionService.saveAssistantMessage(run.getSessionId(), message,
                components.toString(), pack.getResponseLanguage(), "ORCHESTRATOR", modelName);
        sessionService.savePack(session, pack);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("messageId", saved.getId());
        payload.put("message", message);
        payload.put("responseLanguage", pack.getResponseLanguage());
        payload.put("components", mapper.convertValue(components, List.class));
        run.emit("UI_UPDATE", payload);
        run.emit("RUN_COMPLETED", Map.of("messageId", saved.getId(),
                "fallbackUsed", run.isFallbackUsed()));
    }

    // ---- gated tool execution (the ONLY execution path; see risk-policy.md) ----

    private String executeGated(AgentRun run, AgentToolContext ctx, ToolCallData call,
                                Set<Long> seenIds, Set<String> seenUrls) {
        long started = System.currentTimeMillis();
        AgentTool tool = toolRegistry.find(call.getName()).orElse(null);
        int retries = 0;
        String skillUsed = null;

        if (tool == null) {
            RecoveryManager.RecoveryPlan plan = recoveryManager.plan(run,
                    AgentErrorType.INVALID_TOOL_NAME, call.getName(),
                    call.getArgumentsJson(), "unknown tool");
            skillUsed = plan.skill();
            if ("repair_tool_selection".equals(plan.skill())
                    && run.getRecoveries().incrementAndGet() <= AgentRun.MAX_RECOVERIES) {
                tool = toolRegistry.nearestName(call.getName())
                        .flatMap(toolRegistry::find).orElse(null);
                retries = 1;
            }
            if (tool == null) {
                trace(run, TraceService.Step.builder()
                        .toolName(call.getName()).argumentsJson(call.getArgumentsJson())
                        .errorType(AgentErrorType.INVALID_TOOL_NAME.name())
                        .recoverySkill(skillUsed).retryCount(retries)
                        .latencyMs(elapsed(started)).success(false));
                return errorJson("unknown tool '" + call.getName() + "'; available tools: "
                        + String.join(", ", toolRegistry.names()));
            }
        }

        ObjectNode rawArgs = jsonSupport.extractObject(call.getArgumentsJson());
        if (rawArgs == null) {
            rawArgs = mapper.createObjectNode();
        }
        ObjectNode args;
        try {
            args = argValidator.validate(tool.parametersSchema(), rawArgs, false);
        } catch (ToolException e) {
            RecoveryManager.RecoveryPlan plan = recoveryManager.plan(run,
                    AgentErrorType.INVALID_TOOL_ARGS, tool.name(),
                    call.getArgumentsJson(), e.getMessage());
            skillUsed = plan.skill();
            run.emit("RECOVERING", status("agent.status.recovering", run));
            if (run.getRecoveries().incrementAndGet() <= AgentRun.MAX_RECOVERIES) {
                retries++;
                try {
                    args = argValidator.validate(tool.parametersSchema(), rawArgs, true);
                } catch (ToolException second) {
                    trace(run, TraceService.Step.builder()
                            .toolName(tool.name()).argumentsJson(call.getArgumentsJson())
                            .errorType(AgentErrorType.INVALID_TOOL_ARGS.name())
                            .recoverySkill(skillUsed).retryCount(retries)
                            .latencyMs(elapsed(started)).success(false));
                    return errorJson("invalid arguments: " + second.getMessage());
                }
            } else {
                return errorJson("invalid arguments: " + e.getMessage());
            }
        }

        // safety gate — model B consulted for MEDIUM/HIGH, deterministic floor kept
        SafetyPolicyEngine.SafetyDecision safety;
        if (tool.riskLevel() == RiskLevel.LOW) {
            safety = safetyEngine.review(run, tool.name(), args, RiskLevel.LOW);
        } else {
            run.emit("SAFETY_CHECKING", status("agent.status.checking", run));
            safety = safetyEngine.review(run, tool.name(), args, tool.riskLevel());
        }
        if (safety.denied()) {
            trace(run, TraceService.Step.builder()
                    .toolName(tool.name()).argumentsJson(args.toString())
                    .safetyDecision(safety.decision()).recoverySkill(skillUsed)
                    .retryCount(retries).latencyMs(elapsed(started)).success(false));
            return errorJson("action denied by safety policy (" + safety.reasonCode()
                    + "); explain this to the user and do not retry");
        }

        run.emit("TOOL_EXECUTING", Map.of("tool", tool.name(),
                "status", msg("agent.status.searching", run)));
        try {
            ObjectNode result = tool.execute(ctx, args);
            // relax_constraints: one automatic retry when a search finds nothing
            if ("search_products".equals(tool.name()) && result.path("total").asInt() == 0
                    && run.getRecoveries().incrementAndGet() <= AgentRun.MAX_RECOVERIES) {
                run.emit("RECOVERING", status("agent.status.recovering", run));
                skillUsed = "relax_constraints";
                retries++;
                args = relaxSearchArgs(args);
                result = tool.execute(ctx, args);
            }
            collectResultIds(result, seenIds);
            collectResultUrls(result, seenUrls);
            // confirm cards and previews (incl. tokenless ones like a missing
            // address) render as chat components
            String type = result.path("type").asText("");
            if ("ACTION_CONFIRM".equals(type) || "CHECKOUT_PREVIEW".equals(type)
                    || "PAYMENT_CONFIRM".equals(type)) {
                run.getActionResults().add(result);
            }
            trace(run, TraceService.Step.builder()
                    .toolName(tool.name()).argumentsJson(args.toString())
                    .safetyDecision(safety.decision())
                    .executionResultJson(result.toString())
                    .recoverySkill(skillUsed).retryCount(retries)
                    .latencyMs(elapsed(started)).success(true));
            run.emit("TOOL_RESULT", Map.of("tool", tool.name(),
                    "status", msg("agent.status.comparing", run)));
            return result.toString();
        } catch (ToolException e) {
            // reword_and_retry: business error goes back to the orchestrator
            trace(run, TraceService.Step.builder()
                    .toolName(tool.name()).argumentsJson(args.toString())
                    .safetyDecision(safety.decision())
                    .errorType(e.getErrorType().name())
                    .recoverySkill("reword_and_retry").retryCount(retries)
                    .latencyMs(elapsed(started)).success(false));
            return errorJson(e.getMessage());
        }
    }

    // ---- model call with one classified retry ----

    private ChatResult callModel(AgentRun run, ModelSlotResolver.ResolvedSlot orch,
                                 List<ObjectNode> toolSchemas, List<ChatMessage> messages) {
        for (int attempt = 0; ; attempt++) {
            run.checkBudget();
            run.getModelCalls().incrementAndGet();
            long started = System.currentTimeMillis();
            try {
                ChatResult result = gateway.chat(orch.provider(), orch.slot(),
                        toolSchemas, messages, toolSchemas == null);
                trace(run, TraceService.Step.builder()
                        .modelSlot("ORCHESTRATOR").modelName(orch.slot().getModelName())
                        .retryCount(attempt).latencyMs(elapsed(started)).success(true));
                return result;
            } catch (ModelGatewayException e) {
                trace(run, TraceService.Step.builder()
                        .modelSlot("ORCHESTRATOR").modelName(orch.slot().getModelName())
                        .errorType(e.getErrorType().name())
                        .recoverySkill("retry_once_then_fallback").retryCount(attempt)
                        .latencyMs(elapsed(started)).success(false));
                boolean retryable = e.getErrorType() == AgentErrorType.MODEL_TIMEOUT
                        || e.getErrorType() == AgentErrorType.MODEL_HTTP_ERROR;
                if (!retryable || attempt >= 1
                        || run.getRecoveries().incrementAndGet() > AgentRun.MAX_RECOVERIES) {
                    throw e;
                }
                run.emit("RECOVERING", status("agent.status.recovering", run));
            }
        }
    }

    // ---- prompt assembly ----

    private List<ChatMessage> buildMessages(AgentRun run, AgentSession session,
                                            ContextPack pack,
                                            ModelSlotResolver.ResolvedSlot orch) {
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("responseLanguage", run.getResponseLanguage());
        vars.put("maxToolCalls", String.valueOf(AgentRun.MAX_TOOL_CALLS));
        vars.put("contextPack", compactPack(run, pack));
        String system = promptManager.render(orch.template(), vars,
                promptManager.intentTags(run.getUserMessage()));

        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(system));
        List<AgentMessage> history = sessionService.messages(run.getSessionId());
        int from = Math.max(0, history.size() - 12);
        for (int i = from; i < history.size(); i++) {
            AgentMessage m = history.get(i);
            if ("user".equals(m.getRole())) {
                messages.add(ChatMessage.user(m.getContent()));
            } else if ("assistant".equals(m.getRole())) {
                messages.add(ChatMessage.assistant(m.getContent()));
            }
        }
        // the current user message was persisted before the run started; make
        // sure it is the last entry even if history trimming dropped it
        if (messages.size() == 1
                || !run.getUserMessage().equals(messages.get(messages.size() - 1).getContent())) {
            messages.add(ChatMessage.user(run.getUserMessage()));
        }
        return messages;
    }

    /** reduced pack view for the prompt (lastUiPlan etc. excluded) */
    private String compactPack(AgentRun run, ContextPack pack) {
        ObjectNode node = mapper.createObjectNode();
        node.set("activeConstraints", mapper.valueToTree(pack.getActiveConstraints()));
        node.set("candidateProductIds", mapper.valueToTree(pack.getCandidateProductIds()));
        node.set("pinnedProductIds", mapper.valueToTree(pack.getPinnedProductIds()));
        node.set("rejectedProductIds", mapper.valueToTree(pack.getRejectedProductIds()));
        if (StringUtils.hasText(pack.getSessionSummary())) {
            node.put("sessionSummary", pack.getSessionSummary());
        }
        // the user's unpaid orders exist across ALL sessions — without this
        // the model assumes "nothing to pay here" and never calls
        // prepare_pay_order (observed with real providers)
        List<Order> unpaid = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, run.getUserId())
                .eq(Order::getStatus, OrderStatus.PENDING_PAYMENT)
                .orderByDesc(Order::getId)
                .last("LIMIT 3"));
        if (!unpaid.isEmpty()) {
            ArrayNode arr = node.putArray("unpaidOrders");
            for (Order order : unpaid) {
                ObjectNode entry = arr.addObject();
                entry.put("orderId", order.getId());
                entry.put("orderNo", order.getOrderNo());
                entry.put("totalAmount", order.getTotalAmount().doubleValue());
            }
        }
        // outstanding confirm cards, compact: the model must know a
        // confirmation is pending so it can adjust it (a new prepare call
        // supersedes) instead of claiming the action happened
        if (!pack.getPendingActions().isEmpty()) {
            ArrayNode pending = node.putArray("pendingConfirmations");
            for (Map<String, Object> component : pack.getPendingActions()) {
                ObjectNode entry = pending.addObject();
                entry.put("action", String.valueOf(
                        component.getOrDefault("action", component.get("type"))));
                if (component.get("orderNo") != null) {
                    entry.put("orderNo", String.valueOf(component.get("orderNo")));
                }
                if (component.get("totalAmount") != null) {
                    entry.put("totalAmount", String.valueOf(component.get("totalAmount")));
                }
                JsonNode items = mapper.valueToTree(component.get("items"));
                if (items != null && items.isArray()) {
                    ArrayNode compact = entry.putArray("items");
                    for (JsonNode item : items) {
                        ObjectNode line = compact.addObject();
                        line.put("productId",
                                item.path("id").asLong(item.path("productId").asLong()));
                        line.put("name", item.path("name").asText(null));
                        line.put("quantity", item.path("quantity").asInt(1));
                    }
                }
            }
        }
        if (!pack.getRecentActionOutcomes().isEmpty()) {
            node.set("recentActionOutcomes",
                    mapper.valueToTree(pack.getRecentActionOutcomes()));
        }
        return node.toString();
    }

    /**
     * Older turns are folded into a deterministic digest once the session grows
     * past the token budget. (A model-written summary is a later refinement —
     * the digest keeps decisions visible and is safe when models are down.)
     */
    private void summarizeIfNeeded(AgentRun run, AgentSession session, ContextPack pack) {
        List<AgentMessage> history = sessionService.messages(run.getSessionId());
        if (history.size() <= 24) {
            return;
        }
        StringBuilder digest = new StringBuilder();
        for (int i = 0; i < history.size() - 12 && digest.length() < 1000; i++) {
            AgentMessage m = history.get(i);
            digest.append("user".equals(m.getRole()) ? "U: " : "A: ")
                    .append(truncate(m.getContent(), 80)).append('\n');
        }
        pack.setSessionSummary(digest.toString());
    }

    // ---- fallback: deterministic keyword search, no models involved ----

    private void fallback(AgentRun run, AgentSession session, ContextPack pack,
                          String messageKey) {
        run.setFallbackUsed(true);
        BigDecimal maxPrice = extractPriceHint(run.getUserMessage());
        List<String> terms = extractTerms(run.getUserMessage());

        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, ProductStatus.ON_SALE)
                .le(maxPrice != null, Product::getPrice, maxPrice)
                .orderByDesc(Product::getSales)
                .last("LIMIT 8");
        if (!terms.isEmpty()) {
            wrapper.and(w -> {
                for (String term : terms) {
                    w.or(t -> t.like(Product::getName, term)
                            .or().like(Product::getSubtitle, term)
                            .or().like(Product::getDescription, term));
                }
            });
        }
        List<Product> products = productMapper.selectList(wrapper);
        if (products.isEmpty()) {
            products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                    .eq(Product::getStatus, ProductStatus.ON_SALE)
                    .orderByDesc(Product::getSales)
                    .last("LIMIT 8"));
        }
        List<Long> ids = products.stream().map(Product::getId).toList();

        ArrayNode components = mapper.createArrayNode();
        components.add(uiAssembler.productGrid(ids));
        components.add(uiAssembler.suggestedQuestionsFallback(run.getLocale()));
        String message = msg(messageKey, run);

        pack.setCandidateProductIds(new ArrayList<>(ids));
        // record a plan so GET /state can re-hydrate the grid after a reload
        ObjectNode plan = mapper.createObjectNode();
        ObjectNode gridPlan = plan.putArray("components").addObject();
        gridPlan.put("type", "PRODUCT_GRID");
        ArrayNode planIds = gridPlan.putArray("productIds");
        ids.forEach(planIds::add);
        pack.setLastUiPlan(plan);
        AgentMessage saved = sessionService.saveAssistantMessage(run.getSessionId(), message,
                components.toString(), run.getResponseLanguage(), null, null);
        sessionService.savePack(session, pack);
        trace(run, TraceService.Step.builder()
                .recoverySkill("safe_keyword_search").fallbackUsed(true).success(true));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("messageId", saved.getId());
        payload.put("message", message);
        payload.put("responseLanguage", run.getResponseLanguage());
        payload.put("components", mapper.convertValue(components, List.class));
        run.emit("UI_UPDATE", payload);
        run.emit("RUN_COMPLETED", Map.of("messageId", saved.getId(), "fallbackUsed", true));
    }

    // ---- helpers ----

    private ObjectNode synthesize(AgentRun run, ChatResult result, Set<Long> seenIds) {
        ObjectNode parsed = mapper.createObjectNode();
        String content = result == null ? null : result.getContent();
        parsed.put("message", StringUtils.hasText(content)
                ? content : msg("agent.fallback.message", run));
        ObjectNode uiPlan = parsed.putObject("uiPlan");
        ArrayNode components = uiPlan.putArray("components");
        if (!seenIds.isEmpty()) {
            ObjectNode grid = components.addObject();
            grid.put("type", "PRODUCT_GRID");
            ArrayNode ids = grid.putArray("productIds");
            seenIds.stream().limit(8).forEach(ids::add);
        }
        return parsed;
    }

    private boolean invalidFinal(ObjectNode parsed) {
        return parsed == null || !parsed.hasNonNull("message");
    }

    private void normalizeCallIds(List<ToolCallData> calls) {
        for (int i = 0; i < calls.size(); i++) {
            if (!StringUtils.hasText(calls.get(i).getId())) {
                calls.get(i).setId("call_" + i);
            }
        }
    }

    /** widen a fruitless search: drop features, widen price bounds by 30% */
    private ObjectNode relaxSearchArgs(ObjectNode args) {
        ObjectNode relaxed = args.deepCopy();
        relaxed.remove("features");
        if (relaxed.hasNonNull("maxPrice")) {
            relaxed.put("maxPrice", relaxed.get("maxPrice").asDouble() * 1.3);
        }
        if (relaxed.hasNonNull("minPrice")) {
            relaxed.put("minPrice", relaxed.get("minPrice").asDouble() * 0.7);
        }
        return relaxed;
    }

    /** product ids that legitimately appeared in tool results this run */
    private void collectResultIds(ObjectNode result, Set<Long> seenIds) {
        for (String field : List.of("products", "items")) {
            for (JsonNode node : result.path(field)) {
                if (node.hasNonNull("id")) {
                    seenIds.add(node.get("id").asLong());
                }
                if (node.hasNonNull("productId")) {
                    seenIds.add(node.get("productId").asLong());
                }
            }
        }
        if (result.path("product").hasNonNull("id")) {
            seenIds.add(result.path("product").get("id").asLong());
        }
        if (result.hasNonNull("id")) {
            seenIds.add(result.get("id").asLong());
        }
    }

    /**
     * Sticky workspace merge: PRODUCT_GRID and COMPARISON_TABLE persist across
     * turns until the model plans a new component of that type or signals
     * intentShift — the display only changes when explicitly "toggled", so the
     * model need not re-emit the grid every round. Per-turn components
     * (SOURCE_LIST, SUGGESTED_QUESTIONS) always come from the new plan only.
     */
    private ObjectNode mergeWorkspace(JsonNode oldPlan, JsonNode newPlan,
                                      boolean intentShift) {
        Map<String, JsonNode> sticky = new LinkedHashMap<>();
        if (!intentShift && oldPlan != null) {
            for (JsonNode component : oldPlan.path("components")) {
                String type = component.path("type").asText("");
                if ("PRODUCT_GRID".equals(type) || "COMPARISON_TABLE".equals(type)) {
                    sticky.put(type, component);
                }
            }
        }
        List<JsonNode> perTurn = new ArrayList<>();
        if (newPlan != null) {
            for (JsonNode component : newPlan.path("components")) {
                String type = component.path("type").asText("");
                if ("PRODUCT_GRID".equals(type) || "COMPARISON_TABLE".equals(type)) {
                    sticky.put(type, component);
                } else {
                    perTurn.add(component);
                }
            }
        }
        // a comparison must never stand alone: real models often plan only
        // the table on a first-turn compare, leaving the workspace without
        // product cards — derive a grid from the compared products
        if (sticky.containsKey("COMPARISON_TABLE") && !sticky.containsKey("PRODUCT_GRID")) {
            ObjectNode grid = mapper.createObjectNode();
            grid.put("type", "PRODUCT_GRID");
            grid.set("productIds",
                    sticky.get("COMPARISON_TABLE").path("productIds").deepCopy());
            sticky.put("PRODUCT_GRID", grid);
        }
        ObjectNode merged = mapper.createObjectNode();
        ArrayNode comps = merged.putArray("components");
        // stable display order: cards first, then the comparison
        for (String type : List.of("PRODUCT_GRID", "COMPARISON_TABLE")) {
            if (sticky.containsKey(type)) {
                comps.add(sticky.get(type));
            }
        }
        perTurn.forEach(comps::add);
        return merged;
    }

    /**
     * web URLs that legitimately appeared in tool results this run — the only
     * URLs a SOURCE_LIST may show (the model cannot fabricate sources)
     */
    private void collectResultUrls(ObjectNode result, Set<String> seenUrls) {
        for (String field : List.of("results", "sources", "findings", "videos")) {
            for (JsonNode node : result.path(field)) {
                for (String urlField : List.of("url", "sourceUrl")) {
                    String url = node.path(urlField).asText("");
                    if (url.startsWith("http")) {
                        seenUrls.add(url);
                    }
                }
            }
        }
    }

    private List<Long> collectDisplayedIds(ArrayNode components) {
        List<Long> ids = new ArrayList<>();
        for (JsonNode component : components) {
            for (JsonNode product : component.path("products")) {
                long id = product.path("id").asLong();
                if (id > 0 && !ids.contains(id)) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    private BigDecimal extractPriceHint(String message) {
        if (!StringUtils.hasText(message)) {
            return null;
        }
        Matcher matcher = PRICE_HINT.matcher(message);
        if (matcher.find()) {
            String value = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            try {
                return new BigDecimal(value);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private List<String> extractTerms(String message) {
        List<String> terms = new ArrayList<>();
        if (!StringUtils.hasText(message)) {
            return terms;
        }
        for (String token : message.toLowerCase().split("[^a-zA-Z]+")) {
            if (token.length() >= 3 && !STOPWORDS.contains(token) && !terms.contains(token)) {
                terms.add(token);
            }
            if (terms.size() >= 4) {
                break;
            }
        }
        return terms;
    }

    /** tool-result payload telling the orchestrator model what went wrong */
    private String errorJson(String message) {
        ObjectNode node = mapper.createObjectNode();
        node.put("error", message);
        return node.toString();
    }

    private Map<String, Object> status(String key, AgentRun run) {
        return Map.of("status", msg(key, run), "key", key);
    }

    private String msg(String key, AgentRun run) {
        return messageSource.getMessage(key, null, key, run.getLocale());
    }

    private void trace(AgentRun run, TraceService.Step.StepBuilder step) {
        traceService.record(run, step.build());
    }

    private static int elapsed(long started) {
        return (int) (System.currentTimeMillis() - started);
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
