package com.example.weborder.agent.service;

import java.util.List;
import java.util.Map;

/** Executes user-confirmed agent actions through the normal business APIs. */
public interface AgentActionService {

    /**
     * @param selectedProductIds subset of the prepared products the user kept
     *                           ticked on the confirm card; null = all of them
     */
    Map<String, Object> confirm(Long userId, String token, List<Long> selectedProductIds);

    void cancel(Long userId, String token);
}
