package com.example.weborder.agent.runtime;

import com.example.weborder.exception.BusinessException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * In-memory run registry. Completed runs stay subscribable for 10 minutes
 * (SSE reconnect / late attach); the durable record is agent_message+agent_trace.
 */
@Component
public class AgentRunRegistry {

    private static final Duration RETENTION = Duration.ofMinutes(10);

    private final Map<String, AgentRun> runs = new ConcurrentHashMap<>();
    private final Map<Long, String> activeBySession = new ConcurrentHashMap<>();

    /** registers and marks the session busy; one active run per session */
    public void start(AgentRun run) {
        purge();
        String existing = activeBySession.putIfAbsent(run.getSessionId(), run.getRunId());
        if (existing != null) {
            AgentRun other = runs.get(existing);
            if (other != null && !other.isTerminal()) {
                throw new BusinessException(409, "error.agent.run.active");
            }
            activeBySession.put(run.getSessionId(), run.getRunId());
        }
        runs.put(run.getRunId(), run);
    }

    public void finish(AgentRun run) {
        activeBySession.remove(run.getSessionId(), run.getRunId());
    }

    public AgentRun get(String runId) {
        purge();
        AgentRun run = runs.get(runId);
        if (run == null) {
            throw new BusinessException("error.agent.run.notfound");
        }
        return run;
    }

    private void purge() {
        Instant cutoff = Instant.now().minus(RETENTION);
        runs.values().removeIf(r -> r.isTerminal()
                && r.getFinishedAt() != null && r.getFinishedAt().isBefore(cutoff));
    }
}
