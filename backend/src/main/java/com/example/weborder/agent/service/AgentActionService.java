package com.example.weborder.agent.service;

import java.util.Map;

/** Executes user-confirmed agent actions through the normal business APIs. */
public interface AgentActionService {

    Map<String, Object> confirm(Long userId, String token);

    void cancel(Long userId, String token);
}
