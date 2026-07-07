package com.example.weborder.agent.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Lenient JSON extraction from model output (handles fences and prose). */
@Component
@RequiredArgsConstructor
public class JsonSupport {

    private final ObjectMapper mapper;

    /** first balanced {...} block parsed as an object, or null */
    public ObjectNode extractObject(String text) {
        if (text == null) {
            return null;
        }
        int start = text.indexOf('{');
        while (start >= 0) {
            int depth = 0;
            boolean inString = false;
            for (int i = start; i < text.length(); i++) {
                char c = text.charAt(i);
                if (inString) {
                    if (c == '\\') {
                        i++;
                    } else if (c == '"') {
                        inString = false;
                    }
                    continue;
                }
                if (c == '"') {
                    inString = true;
                } else if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        try {
                            JsonNode node = mapper.readTree(text.substring(start, i + 1));
                            if (node.isObject()) {
                                return (ObjectNode) node;
                            }
                        } catch (Exception ignored) {
                            // try the next candidate start
                        }
                        break;
                    }
                }
            }
            start = text.indexOf('{', start + 1);
        }
        return null;
    }
}
