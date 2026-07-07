package com.example.weborder.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.example.weborder.agent.dto.AgentChatDTO;
import com.example.weborder.agent.dto.AgentContextProductDTO;
import com.example.weborder.agent.runtime.AgentOrchestrator;
import com.example.weborder.agent.runtime.AgentRun;
import com.example.weborder.agent.runtime.AgentRunRegistry;
import com.example.weborder.agent.runtime.LanguageResolver;
import com.example.weborder.agent.runtime.UiProtocolAssembler;
import com.example.weborder.agent.service.AgentSessionService;
import com.example.weborder.common.Result;
import com.example.weborder.entity.AgentContextProduct;
import com.example.weborder.entity.AgentSession;
import com.example.weborder.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * User-facing agent API: sessions, messages (async runs + SSE events) and the
 * session context basket ("Add to Agent"). All routes require login via the
 * global /api/** Sa-Token rule.
 */
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    /** SSE timeout, comfortably above the run wall-clock budget (60s) */
    private static final long SSE_TIMEOUT_MS = 180_000L;

    private final AgentSessionService sessionService;
    private final AgentRunRegistry runRegistry;
    private final AgentOrchestrator orchestrator;
    private final LanguageResolver languageResolver;
    private final UiProtocolAssembler uiAssembler;
    @Qualifier("agentRunExecutor")
    private final ThreadPoolTaskExecutor agentRunExecutor;

    // ---- sessions ----

    @PostMapping("/sessions")
    public Result<AgentSession> create() {
        return Result.success(sessionService.create(StpUtil.getLoginIdAsLong()));
    }

    @GetMapping("/sessions")
    public Result<List<AgentSession>> list() {
        return Result.success(sessionService.list(StpUtil.getLoginIdAsLong()));
    }

    @GetMapping("/sessions/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        long userId = StpUtil.getLoginIdAsLong();
        AgentSession session = sessionService.getOwn(userId, id);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("session", session);
        detail.put("messages", sessionService.messages(id));
        return Result.success(detail);
    }

    /** full pack + re-hydrated last UI plan, for page reloads */
    @GetMapping("/sessions/{id}/state")
    public Result<Map<String, Object>> state(@PathVariable Long id) {
        return Result.success(sessionService.state(StpUtil.getLoginIdAsLong(), id));
    }

    // ---- messages / runs ----

    @PostMapping("/sessions/{id}/messages")
    public Result<Map<String, Object>> send(@PathVariable Long id,
                                            @Valid @RequestBody AgentChatDTO dto) {
        long userId = StpUtil.getLoginIdAsLong();
        AgentSession session = sessionService.getOwn(userId, id);
        String language = languageResolver.resolve(dto.getPreferredLanguage(), dto.getText(),
                dto.getUiLocale(), session.getResponseLanguage(),
                LocaleContextHolder.getLocale());
        AgentRun run = new AgentRun(id, userId, dto.getText(), language,
                languageResolver.toLocale(language));
        runRegistry.start(run); // 409 if this session already has an active run
        sessionService.saveUserMessage(id, dto.getText(), language);
        try {
            agentRunExecutor.execute(() -> orchestrator.execute(run));
        } catch (RejectedExecutionException e) {
            run.emit("RUN_FAILED", Map.of("message", "server busy"));
            runRegistry.finish(run);
            throw new BusinessException(503, "error.agent.busy");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("runId", run.getRunId());
        body.put("responseLanguage", language);
        return Result.success(body);
    }

    /**
     * SSE event stream for a run. Buffered events are replayed, so subscribing
     * after POST /messages returns never loses events. EventSource cannot set
     * headers — Sa-Token also accepts the token as a request parameter.
     */
    @GetMapping("/runs/{runId}/events")
    public SseEmitter events(@PathVariable String runId) {
        AgentRun run = runRegistry.get(runId);
        if (!run.getUserId().equals(StpUtil.getLoginIdAsLong())) {
            throw new BusinessException("error.agent.run.notfound");
        }
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        run.subscribe(emitter);
        return emitter;
    }

    // ---- context basket ("Add to Agent") ----

    @GetMapping("/sessions/{id}/context-products")
    public Result<List<Map<String, Object>>> contextProducts(@PathVariable Long id) {
        long userId = StpUtil.getLoginIdAsLong();
        sessionService.getOwn(userId, id);
        List<AgentContextProduct> entries = sessionService.contextProducts(id);
        List<Long> ids = entries.stream().map(AgentContextProduct::getProductId).toList();
        Map<Long, JsonNode> cards = new HashMap<>();
        for (JsonNode card : uiAssembler.productGrid(ids).path("products")) {
            cards.put(card.path("id").asLong(), card);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (AgentContextProduct entry : entries) {
            JsonNode card = cards.get(entry.getProductId());
            if (card == null) {
                continue; // product no longer on sale
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("productId", entry.getProductId());
            item.put("sourcePage", entry.getSourcePage());
            item.put("pinned", Integer.valueOf(1).equals(entry.getPinned()));
            item.put("product", card);
            result.add(item);
        }
        return Result.success(result);
    }

    @PostMapping("/sessions/{id}/context-products")
    public Result<Void> addContextProduct(@PathVariable Long id,
                                          @Valid @RequestBody AgentContextProductDTO dto) {
        sessionService.addContextProduct(StpUtil.getLoginIdAsLong(), id,
                dto.getProductId(), dto.getSourcePage());
        return Result.success();
    }

    @DeleteMapping("/sessions/{id}/context-products/{productId}")
    public Result<Void> removeContextProduct(@PathVariable Long id,
                                             @PathVariable Long productId) {
        sessionService.removeContextProduct(StpUtil.getLoginIdAsLong(), id, productId);
        return Result.success();
    }

    @PutMapping("/sessions/{id}/context-products/{productId}/pin")
    public Result<Void> pinContextProduct(@PathVariable Long id, @PathVariable Long productId,
                                          @RequestParam boolean pinned) {
        sessionService.pinContextProduct(StpUtil.getLoginIdAsLong(), id, productId, pinned);
        return Result.success();
    }
}
