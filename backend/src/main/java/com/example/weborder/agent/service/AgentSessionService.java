package com.example.weborder.agent.service;

import com.example.weborder.agent.runtime.ContextPack;
import com.example.weborder.entity.AgentContextProduct;
import com.example.weborder.entity.AgentMessage;
import com.example.weborder.entity.AgentSession;
import java.util.List;
import java.util.Map;

public interface AgentSessionService {

    AgentSession create(Long userId);

    List<AgentSession> list(Long userId);

    /** ownership-checked lookup */
    AgentSession getOwn(Long userId, Long sessionId);

    List<AgentMessage> messages(Long sessionId);

    ContextPack loadPack(AgentSession session);

    void savePack(AgentSession session, ContextPack pack);

    AgentMessage saveUserMessage(Long sessionId, String text, String language);

    AgentMessage saveAssistantMessage(Long sessionId, String text, String uiJson,
                                      String language, String modelSlot, String modelName);

    /** full session state for UI rebuild: pack + re-hydrated last UI plan */
    Map<String, Object> state(Long userId, Long sessionId);

    List<AgentContextProduct> contextProducts(Long sessionId);

    void addContextProduct(Long userId, Long sessionId, Long productId, String sourcePage);

    void removeContextProduct(Long userId, Long sessionId, Long productId);

    void pinContextProduct(Long userId, Long sessionId, Long productId, boolean pinned);

    /**
     * Called when a pending action settles (confirmed/denied/cancelled):
     * removes it from the pack's pending list and records the outcome so the
     * orchestrator sees it on the next turn. Best-effort — never throws.
     */
    void settlePendingAction(Long userId, Long sessionId, String token,
                             Map<String, Object> outcome);

    /**
     * Adds a confirm card minted OUTSIDE a run (e.g. the payment card chained
     * after a confirmed checkout) to the pack's pending list so it survives
     * turns and reloads. Best-effort — never throws.
     */
    void addPendingAction(Long userId, Long sessionId, Map<String, Object> component);
}
