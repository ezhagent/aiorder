package com.example.weborder.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * All business tools the agent may call. Registration is by Spring bean
 * collection — a tool exists here or it cannot be executed at all.
 */
@Component
public class ToolRegistry {

    private final Map<String, AgentTool> tools = new LinkedHashMap<>();
    private final ObjectMapper mapper;

    public ToolRegistry(List<AgentTool> toolBeans, ObjectMapper mapper) {
        this.mapper = mapper;
        for (AgentTool tool : toolBeans) {
            tools.put(tool.name(), tool);
        }
    }

    public Optional<AgentTool> find(String name) {
        return Optional.ofNullable(tools.get(name));
    }

    public List<String> names() {
        return List.copyOf(tools.keySet());
    }

    /** nearest registered name for repair_tool_selection (edit-distance) */
    public Optional<String> nearestName(String wrong) {
        if (wrong == null || wrong.isBlank()) {
            return Optional.empty();
        }
        String best = null;
        int bestDist = Integer.MAX_VALUE;
        for (String name : tools.keySet()) {
            int d = levenshtein(wrong.toLowerCase(), name.toLowerCase());
            if (d < bestDist) {
                bestDist = d;
                best = name;
            }
        }
        // only accept clearly-similar names (e.g. searchProducts -> search_products)
        return bestDist <= Math.max(3, wrong.length() / 3)
                ? Optional.ofNullable(best) : Optional.empty();
    }

    /** OpenAI "tools" array entries for the chat request */
    public List<ObjectNode> openAiSchemas() {
        return tools.values().stream().map(tool -> {
            ObjectNode entry = mapper.createObjectNode();
            entry.put("type", "function");
            ObjectNode fn = entry.putObject("function");
            fn.put("name", tool.name());
            fn.put("description", tool.description());
            fn.set("parameters", tool.parametersSchema());
            return entry;
        }).toList();
    }

    private static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = cur;
            cur = tmp;
        }
        return prev[b.length()];
    }
}
