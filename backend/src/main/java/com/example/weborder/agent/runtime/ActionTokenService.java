package com.example.weborder.agent.runtime;

import com.example.weborder.exception.BusinessException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;

/**
 * One-time, user-bound confirmation tokens for MEDIUM/HIGH actions.
 * In-memory by design (consistent with in-memory Sa-Token sessions): a backend
 * restart voids pending confirmations, which is the safe direction.
 * See docs/agent/risk-policy.md.
 */
@Component
public class ActionTokenService {

    public static final long TTL_SECONDS = 600;

    public record PendingAction(String token, Long userId, Long sessionId, String action,
                                String payloadJson, Instant expiresAt, AtomicBoolean used) {
    }

    private final Map<String, PendingAction> actions = new ConcurrentHashMap<>();

    public PendingAction mint(Long userId, Long sessionId, String action, String payloadJson) {
        purgeExpired();
        PendingAction pending = new PendingAction(UUID.randomUUID().toString(), userId, sessionId,
                action, payloadJson, Instant.now().plusSeconds(TTL_SECONDS), new AtomicBoolean(false));
        actions.put(pending.token(), pending);
        return pending;
    }

    /** Validates and consumes atomically; throws localized BusinessException. */
    public PendingAction consume(String token, Long userId) {
        PendingAction pending = validate(token, userId);
        if (!pending.used().compareAndSet(false, true)) {
            throw new BusinessException("error.agent.action.used");
        }
        return pending;
    }

    /** Same validation as consume, but leaves the token usable. */
    public PendingAction peek(String token, Long userId) {
        return validate(token, userId);
    }

    /** true while the token can still be confirmed (drives pending UI cards) */
    public boolean isActive(String token) {
        PendingAction pending = token == null ? null : actions.get(token);
        return pending != null && !pending.used().get()
                && Instant.now().isBefore(pending.expiresAt());
    }

    private PendingAction validate(String token, Long userId) {
        PendingAction pending = actions.get(token);
        if (pending == null) {
            throw new BusinessException("error.agent.action.notfound");
        }
        // ownership first: another user learns nothing about the token's state
        if (!pending.userId().equals(userId)) {
            throw new BusinessException(403, "error.agent.action.forbidden");
        }
        if (Instant.now().isAfter(pending.expiresAt())) {
            actions.remove(token);
            throw new BusinessException("error.agent.action.expired");
        }
        return pending;
    }

    public void cancel(String token, Long userId) {
        PendingAction pending = actions.get(token);
        if (pending == null) {
            return; // cancel is idempotent
        }
        if (!pending.userId().equals(userId)) {
            throw new BusinessException(403, "error.agent.action.forbidden");
        }
        actions.remove(token);
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        actions.values().removeIf(a -> now.isAfter(a.expiresAt()));
    }
}
