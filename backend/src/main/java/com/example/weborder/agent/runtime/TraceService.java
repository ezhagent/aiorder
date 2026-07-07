package com.example.weborder.agent.runtime;

import com.example.weborder.entity.AgentTrace;
import com.example.weborder.mapper.AgentTraceMapper;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Writes one agent_trace row per runtime step (best-effort, never breaks a run). */
@Slf4j
@Component
@RequiredArgsConstructor
public class TraceService {

    private final AgentTraceMapper traceMapper;

    @Builder
    public record Step(String modelSlot, String modelName, String toolName,
                       String argumentsJson, String safetyDecision, String executionResultJson,
                       String errorType, String recoverySkill, int retryCount,
                       boolean fallbackUsed, Integer latencyMs, boolean success) {
    }

    public void record(AgentRun run, Step step) {
        try {
            AgentTrace trace = new AgentTrace();
            trace.setSessionId(run.getSessionId());
            trace.setRunId(run.getRunId());
            trace.setStepIndex(run.getTraceStep().getAndIncrement());
            trace.setModelSlot(step.modelSlot());
            trace.setModelName(step.modelName());
            trace.setToolName(step.toolName());
            trace.setArgumentsJson(step.argumentsJson());
            trace.setSafetyDecision(step.safetyDecision());
            trace.setExecutionResultJson(truncate(step.executionResultJson(), 4000));
            trace.setErrorType(step.errorType());
            trace.setRecoverySkill(step.recoverySkill());
            trace.setRetryCount(step.retryCount());
            trace.setFallbackUsed(step.fallbackUsed() ? 1 : 0);
            trace.setLatencyMs(step.latencyMs());
            trace.setSuccess(step.success() ? 1 : 0);
            traceMapper.insert(trace);
        } catch (Exception e) {
            log.warn("trace write failed for run {}: {}", run.getRunId(), e.getMessage());
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
