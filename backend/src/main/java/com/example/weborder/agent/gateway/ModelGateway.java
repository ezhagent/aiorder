package com.example.weborder.agent.gateway;

import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.service.ApiKeyCrypto;
import com.example.weborder.entity.AgentModelProvider;
import com.example.weborder.entity.AgentModelSlot;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * OpenAI-compatible chat/completions client (java.net.http, no extra deps).
 * Model names, endpoints and keys come from admin configuration only — nothing
 * is hard-coded. API keys are never logged and never appear in results.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ModelGateway {

    private final ApiKeyCrypto crypto;
    private final ObjectMapper mapper;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /**
     * One chat/completions round trip.
     *
     * @param toolSchemas OpenAI "tools" array entries; null/empty = no tools
     * @param jsonMode    ask for a JSON object response (only sent when the
     *                    slot declares structured-output support)
     */
    public ChatResult chat(AgentModelProvider provider, AgentModelSlot slot,
                           List<ObjectNode> toolSchemas, List<ChatMessage> messages,
                           boolean jsonMode) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", slot.getModelName());
        if (slot.getTemperature() != null) {
            body.put("temperature", slot.getTemperature().doubleValue());
        }
        if (slot.getMaxTokens() != null && slot.getMaxTokens() > 0) {
            body.put("max_tokens", slot.getMaxTokens());
        }
        if (jsonMode && Integer.valueOf(1).equals(slot.getSupportsStructuredOutput())) {
            body.putObject("response_format").put("type", "json_object");
        }
        ArrayNode msgs = body.putArray("messages");
        for (ChatMessage m : messages) {
            msgs.add(toNode(m));
        }
        if (toolSchemas != null && !toolSchemas.isEmpty()
                && Integer.valueOf(1).equals(slot.getSupportsTools())) {
            ArrayNode tools = body.putArray("tools");
            toolSchemas.forEach(tools::add);
        }
        return execute(provider, body);
    }

    /**
     * Admin "Test Connection": reachability, auth, basic generation and
     * (optionally) tool-call support. Never returns key material.
     */
    public Map<String, Object> testConnection(AgentModelProvider provider, String modelName) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("basicOk", false);
        report.put("toolsOk", false);
        long start = System.currentTimeMillis();
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("model", modelName);
            body.put("max_tokens", 16);
            ArrayNode msgs = body.putArray("messages");
            msgs.add(toNode(ChatMessage.user("Reply with the single word OK.")));
            ChatResult basic = execute(provider, body);
            report.put("basicOk", true);
            report.put("latencyMs", System.currentTimeMillis() - start);
            report.put("sample", truncate(basic.getContent(), 80));
        } catch (ModelGatewayException e) {
            report.put("latencyMs", System.currentTimeMillis() - start);
            report.put("error", e.getErrorType() + ": " + truncate(e.getMessage(), 300));
            return report;
        }
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("model", modelName);
            body.put("max_tokens", 64);
            ArrayNode msgs = body.putArray("messages");
            msgs.add(toNode(ChatMessage.user("Call the ping tool now.")));
            ArrayNode tools = body.putArray("tools");
            ObjectNode tool = tools.addObject();
            tool.put("type", "function");
            ObjectNode fn = tool.putObject("function");
            fn.put("name", "ping");
            fn.put("description", "Connectivity probe. Call with no arguments.");
            fn.putObject("parameters").put("type", "object");
            ChatResult probe = execute(provider, body);
            report.put("toolsOk", probe.hasToolCalls());
        } catch (ModelGatewayException e) {
            report.put("toolsError", e.getErrorType() + ": " + truncate(e.getMessage(), 200));
        }
        return report;
    }

    private ChatResult execute(AgentModelProvider provider, ObjectNode body) {
        String url = provider.getBaseUrl().replaceAll("/+$", "") + "/chat/completions";
        int timeoutMs = provider.getTimeoutMs() != null ? provider.getTimeoutMs() : 60000;
        // config problems (bad URL, undecryptable API key after an
        // AGENT_MASTER_KEY change, …) must surface as gateway errors — every
        // caller knows how to degrade from those, none expects a raw
        // RuntimeException (observed as HTTP 500 on the confirm endpoint)
        HttpRequest.Builder rb;
        try {
            rb = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
            if (StringUtils.hasText(provider.getApiKeyCiphertext())) {
                rb.header("Authorization",
                        "Bearer " + crypto.decrypt(provider.getApiKeyCiphertext()));
            }
        } catch (RuntimeException e) {
            throw new ModelGatewayException(AgentErrorType.MODEL_HTTP_ERROR,
                    "provider configuration unusable: " + e.getMessage(), e);
        }
        long start = System.currentTimeMillis();
        HttpResponse<String> response;
        try {
            response = http.send(rb.build(), HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            throw new ModelGatewayException(AgentErrorType.MODEL_TIMEOUT,
                    "model call timed out after " + timeoutMs + "ms", e);
        } catch (IOException e) {
            throw new ModelGatewayException(AgentErrorType.MODEL_HTTP_ERROR,
                    "model endpoint unreachable: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelGatewayException(AgentErrorType.MODEL_HTTP_ERROR, "interrupted", e);
        }
        if (response.statusCode() != 200) {
            throw new ModelGatewayException(AgentErrorType.MODEL_HTTP_ERROR,
                    "HTTP " + response.statusCode() + ": " + truncate(response.body(), 300));
        }
        return parse(response.body(), System.currentTimeMillis() - start);
    }

    private ChatResult parse(String body, long latencyMs) {
        try {
            JsonNode root = mapper.readTree(body);
            JsonNode choice = root.path("choices").path(0);
            JsonNode message = choice.path("message");
            ChatResult result = new ChatResult();
            result.setLatencyMs(latencyMs);
            result.setModelName(root.path("model").asText(null));
            result.setFinishReason(choice.path("finish_reason").asText(null));
            result.setContent(message.path("content").isNull()
                    ? null : message.path("content").asText(null));
            JsonNode calls = message.path("tool_calls");
            if (calls.isArray() && !calls.isEmpty()) {
                result.setToolCalls(java.util.stream.StreamSupport
                        .stream(calls.spliterator(), false)
                        .map(c -> new ToolCallData(
                                c.path("id").asText(""),
                                c.path("function").path("name").asText(""),
                                c.path("function").path("arguments").asText("{}")))
                        .toList());
            }
            if (result.getContent() == null && !result.hasToolCalls()) {
                throw new ModelGatewayException(AgentErrorType.MODEL_BAD_OUTPUT,
                        "response has neither content nor tool calls");
            }
            return result;
        } catch (ModelGatewayException e) {
            throw e;
        } catch (Exception e) {
            throw new ModelGatewayException(AgentErrorType.MODEL_BAD_OUTPUT,
                    "unparseable completion response: " + truncate(body, 200), e);
        }
    }

    private ObjectNode toNode(ChatMessage m) {
        ObjectNode node = mapper.createObjectNode();
        node.put("role", m.getRole());
        if (m.getContent() != null) {
            node.put("content", m.getContent());
        } else {
            node.putNull("content");
        }
        if (m.getToolCallId() != null) {
            node.put("tool_call_id", m.getToolCallId());
        }
        if (m.getToolCalls() != null && !m.getToolCalls().isEmpty()) {
            ArrayNode calls = node.putArray("tool_calls");
            for (ToolCallData c : m.getToolCalls()) {
                ObjectNode cn = calls.addObject();
                cn.put("id", c.getId());
                cn.put("type", "function");
                ObjectNode fn = cn.putObject("function");
                fn.put("name", c.getName());
                fn.put("arguments", c.getArgumentsJson());
            }
        }
        return node;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
