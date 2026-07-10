package com.example.weborder.agent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.agent.runtime.ActionTokenService;
import com.example.weborder.agent.runtime.ContextPack;
import com.example.weborder.agent.runtime.UiProtocolAssembler;
import com.example.weborder.agent.service.AgentSessionService;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.entity.AgentContextProduct;
import com.example.weborder.entity.AgentMessage;
import com.example.weborder.entity.AgentSession;
import com.example.weborder.entity.Product;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.AgentContextProductMapper;
import com.example.weborder.mapper.AgentMessageMapper;
import com.example.weborder.mapper.AgentSessionMapper;
import com.example.weborder.mapper.ProductMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentSessionServiceImpl implements AgentSessionService {

    private final AgentSessionMapper sessionMapper;
    private final AgentMessageMapper messageMapper;
    private final AgentContextProductMapper contextProductMapper;
    private final ProductMapper productMapper;
    private final UiProtocolAssembler uiAssembler;
    private final ActionTokenService actionTokens;
    private final ObjectMapper mapper;

    @Override
    public AgentSession create(Long userId) {
        AgentSession session = new AgentSession();
        session.setUserId(userId);
        sessionMapper.insert(session);
        return session;
    }

    @Override
    public List<AgentSession> list(Long userId) {
        return sessionMapper.selectList(new LambdaQueryWrapper<AgentSession>()
                .eq(AgentSession::getUserId, userId)
                .orderByDesc(AgentSession::getId)
                .last("LIMIT 20"));
    }

    @Override
    public AgentSession getOwn(Long userId, Long sessionId) {
        AgentSession session = sessionMapper.selectById(sessionId);
        if (session == null || !session.getUserId().equals(userId)) {
            throw new BusinessException("error.agent.session.notfound");
        }
        return session;
    }

    @Override
    public List<AgentMessage> messages(Long sessionId) {
        return messageMapper.selectList(new LambdaQueryWrapper<AgentMessage>()
                .eq(AgentMessage::getSessionId, sessionId)
                .orderByAsc(AgentMessage::getId));
    }

    @Override
    public ContextPack loadPack(AgentSession session) {
        if (StringUtils.hasText(session.getStateJson())) {
            try {
                ContextPack pack = mapper.readValue(session.getStateJson(), ContextPack.class);
                syncPinned(session.getId(), pack);
                return pack;
            } catch (Exception e) {
                log.warn("unreadable state_json for session {}, starting fresh", session.getId());
            }
        }
        ContextPack pack = new ContextPack();
        pack.setResponseLanguage(session.getResponseLanguage());
        pack.setSessionSummary(session.getSummary());
        syncPinned(session.getId(), pack);
        return pack;
    }

    @Override
    public void savePack(AgentSession session, ContextPack pack) {
        try {
            session.setStateJson(mapper.writeValueAsString(pack));
        } catch (Exception e) {
            throw new IllegalStateException("context pack serialization failed", e);
        }
        session.setResponseLanguage(pack.getResponseLanguage());
        session.setSummary(pack.getSessionSummary());
        sessionMapper.updateById(session);
    }

    @Override
    public AgentMessage saveUserMessage(Long sessionId, String text, String language) {
        AgentMessage message = new AgentMessage();
        message.setSessionId(sessionId);
        message.setRole("user");
        message.setContent(text);
        message.setLanguage(language);
        messageMapper.insert(message);
        // first user message becomes the session title
        AgentSession session = sessionMapper.selectById(sessionId);
        if (session != null && !StringUtils.hasText(session.getTitle())) {
            session.setTitle(text.length() > 60 ? text.substring(0, 60) + "…" : text);
            sessionMapper.updateById(session);
        }
        return message;
    }

    @Override
    public AgentMessage saveAssistantMessage(Long sessionId, String text, String uiJson,
                                             String language, String modelSlot, String modelName) {
        AgentMessage message = new AgentMessage();
        message.setSessionId(sessionId);
        message.setRole("assistant");
        message.setContent(text);
        message.setUiJson(uiJson);
        message.setLanguage(language);
        message.setModelSlot(modelSlot);
        message.setModelName(modelName);
        messageMapper.insert(message);
        return message;
    }

    @Override
    public Map<String, Object> state(Long userId, Long sessionId) {
        AgentSession session = getOwn(userId, sessionId);
        ContextPack pack = loadPack(session);
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("sessionId", session.getId());
        state.put("title", session.getTitle());
        state.put("responseLanguage", pack.getResponseLanguage());
        state.put("activeConstraints", pack.getActiveConstraints());
        state.put("pinnedProductIds", pack.getPinnedProductIds());
        state.put("candidateProductIds", pack.getCandidateProductIds());
        state.put("rejectedProductIds", pack.getRejectedProductIds());
        state.put("pendingActions", pack.getPendingActions());
        // re-hydrate the last UI plan fresh from MySQL for page reloads
        com.fasterxml.jackson.databind.node.ArrayNode components = null;
        if (pack.getLastUiPlan() != null) {
            Set<Long> allowed = new HashSet<>(pack.getCandidateProductIds());
            allowed.addAll(pack.getPinnedProductIds());
            AgentToolContext ctx = new AgentToolContext(userId, sessionId,
                    pack.getResponseLanguage(), pack);
            // allowedUrls null: the stored plan's sources were validated when
            // the answer was produced
            components = uiAssembler.hydrate(pack.getLastUiPlan(), allowed, null,
                    List.of(), ctx);
        }
        // confirm cards still awaiting a click survive the reload too
        for (Map<String, Object> pending : pack.getPendingActions()) {
            if (actionTokens.isActive((String) pending.get("token"))) {
                if (components == null) {
                    components = mapper.createArrayNode();
                }
                components.add(mapper.valueToTree(pending));
            }
        }
        if (components != null) {
            state.put("lastComponents", components);
        }
        return state;
    }

    @Override
    public List<AgentContextProduct> contextProducts(Long sessionId) {
        return contextProductMapper.selectList(new LambdaQueryWrapper<AgentContextProduct>()
                .eq(AgentContextProduct::getSessionId, sessionId)
                .orderByAsc(AgentContextProduct::getId));
    }

    @Override
    public void addContextProduct(Long userId, Long sessionId, Long productId, String sourcePage) {
        getOwn(userId, sessionId);
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() != ProductStatus.ON_SALE) {
            throw new BusinessException("error.product.notfound");
        }
        AgentContextProduct existing = contextProductMapper.selectOne(
                new LambdaQueryWrapper<AgentContextProduct>()
                        .eq(AgentContextProduct::getSessionId, sessionId)
                        .eq(AgentContextProduct::getProductId, productId));
        if (existing != null) {
            return; // idempotent
        }
        AgentContextProduct entry = new AgentContextProduct();
        entry.setSessionId(sessionId);
        entry.setProductId(productId);
        entry.setSourcePage(sourcePage);
        entry.setPinned(1); // user-added products are pinned by default
        contextProductMapper.insert(entry);
        refreshPackPins(userId, sessionId);
    }

    @Override
    public void removeContextProduct(Long userId, Long sessionId, Long productId) {
        getOwn(userId, sessionId);
        contextProductMapper.delete(new LambdaQueryWrapper<AgentContextProduct>()
                .eq(AgentContextProduct::getSessionId, sessionId)
                .eq(AgentContextProduct::getProductId, productId));
        refreshPackPins(userId, sessionId);
    }

    @Override
    public void pinContextProduct(Long userId, Long sessionId, Long productId, boolean pinned) {
        getOwn(userId, sessionId);
        AgentContextProduct entry = contextProductMapper.selectOne(
                new LambdaQueryWrapper<AgentContextProduct>()
                        .eq(AgentContextProduct::getSessionId, sessionId)
                        .eq(AgentContextProduct::getProductId, productId));
        if (entry == null) {
            throw new BusinessException("error.product.notfound");
        }
        entry.setPinned(pinned ? 1 : 0);
        contextProductMapper.updateById(entry);
        refreshPackPins(userId, sessionId);
    }

    @Override
    public void settlePendingAction(Long userId, Long sessionId, String token,
                                    Map<String, Object> outcome) {
        try {
            AgentSession session = getOwn(userId, sessionId);
            ContextPack pack = loadPack(session);
            pack.setPendingActions(pack.getPendingActions().stream()
                    .filter(a -> !token.equals(a.get("token")))
                    .toList());
            List<Map<String, Object>> outcomes =
                    new java.util.ArrayList<>(pack.getRecentActionOutcomes());
            outcomes.add(outcome);
            while (outcomes.size() > 3) {
                outcomes.remove(0);
            }
            pack.setRecentActionOutcomes(outcomes);
            savePack(session, pack);
        } catch (Exception e) {
            log.warn("settlePendingAction failed for session {}: {}", sessionId, e.getMessage());
        }
    }

    @Override
    public void addPendingAction(Long userId, Long sessionId, Map<String, Object> component) {
        try {
            AgentSession session = getOwn(userId, sessionId);
            ContextPack pack = loadPack(session);
            List<Map<String, Object>> pending = new java.util.ArrayList<>(pack.getPendingActions());
            pending.add(component);
            pack.setPendingActions(pending);
            savePack(session, pack);
        } catch (Exception e) {
            log.warn("addPendingAction failed for session {}: {}", sessionId, e.getMessage());
        }
    }

    /** agent_context_product is the source of truth for pinned ids in the pack */
    private void syncPinned(Long sessionId, ContextPack pack) {
        pack.setPinnedProductIds(contextProducts(sessionId).stream()
                .filter(p -> Integer.valueOf(1).equals(p.getPinned()))
                .map(AgentContextProduct::getProductId)
                .toList());
    }

    private void refreshPackPins(Long userId, Long sessionId) {
        AgentSession session = getOwn(userId, sessionId);
        ContextPack pack = loadPack(session);
        savePack(session, pack);
    }
}
