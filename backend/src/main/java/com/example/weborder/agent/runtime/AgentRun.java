package com.example.weborder.agent.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.Data;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * One agent run: budgets, buffered SSE events (late subscribers replay the
 * full list) and the trace step counter. See docs/agent/agent-runtime-design.md.
 */
@Data
public class AgentRun {

    public static final int MAX_ITERATIONS = 4;
    public static final int MAX_TOOL_CALLS = 8;
    public static final int MAX_MODEL_CALLS = 10;
    public static final int MAX_RECOVERIES = 2;
    // real providers + the review-research flow (searches + sub-agent call)
    // need more headroom than the original 60s; SSE timeout is 180s
    public static final long WALL_CLOCK_MS = 90_000;

    private final String runId = UUID.randomUUID().toString();
    private final Long sessionId;
    private final Long userId;
    private final String userMessage;
    private final String responseLanguage;
    private final Locale locale;
    private final Instant startedAt = Instant.now();

    private final AtomicInteger iterations = new AtomicInteger();
    private final AtomicInteger toolCalls = new AtomicInteger();
    private final AtomicInteger modelCalls = new AtomicInteger();
    private final AtomicInteger recoveries = new AtomicInteger();
    private final AtomicInteger traceStep = new AtomicInteger();

    private volatile boolean terminal;
    private volatile Instant finishedAt;
    private volatile boolean fallbackUsed;

    /** results of prepare-tools this run, appended to the UI as confirm components */
    private final List<JsonNode> actionResults = new ArrayList<>();

    private final List<Map<String, Object>> events = new CopyOnWriteArrayList<>();
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public AgentRun(Long sessionId, Long userId, String userMessage,
                    String responseLanguage, Locale locale) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.userMessage = userMessage;
        this.responseLanguage = responseLanguage;
        this.locale = locale;
    }

    public void emit(String event, Object data) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("seq", events.size());
        entry.put("event", event);
        entry.put("data", data);
        boolean terminalEvent = "RUN_COMPLETED".equals(event) || "RUN_FAILED".equals(event);
        if (terminalEvent) {
            // set BEFORE sending: a client that reacts instantly to the
            // terminal event (new message on the same session) must already
            // see isTerminal() == true, or it gets a spurious 409
            terminal = true;
            finishedAt = Instant.now();
        }
        events.add(entry);
        for (SseEmitter emitter : emitters) {
            send(emitter, entry);
        }
        if (terminalEvent) {
            for (SseEmitter emitter : emitters) {
                emitter.complete();
            }
            emitters.clear();
        }
    }

    /** attaches an SSE subscriber and replays everything emitted so far */
    public void subscribe(SseEmitter emitter) {
        for (Map<String, Object> entry : events) {
            send(emitter, entry);
        }
        if (terminal) {
            emitter.complete();
            return;
        }
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
    }

    public void checkBudget() {
        if (Instant.now().toEpochMilli() - startedAt.toEpochMilli() > WALL_CLOCK_MS) {
            throw new AgentAbortException(com.example.weborder.agent.AgentErrorType.BUDGET_EXHAUSTED,
                    "wall clock budget exhausted");
        }
        if (iterations.get() > MAX_ITERATIONS || toolCalls.get() > MAX_TOOL_CALLS
                || modelCalls.get() > MAX_MODEL_CALLS) {
            throw new AgentAbortException(com.example.weborder.agent.AgentErrorType.BUDGET_EXHAUSTED,
                    "loop budget exhausted (iterations=" + iterations.get()
                            + ", tools=" + toolCalls.get() + ", models=" + modelCalls.get() + ")");
        }
    }

    private void send(SseEmitter emitter, Map<String, Object> entry) {
        try {
            emitter.send(SseEmitter.event()
                    .id(String.valueOf(entry.get("seq")))
                    .name((String) entry.get("event"))
                    .data(entry.get("data") == null ? Map.of() : entry.get("data")));
        } catch (IOException | IllegalStateException e) {
            emitters.remove(emitter);
        }
    }
}
