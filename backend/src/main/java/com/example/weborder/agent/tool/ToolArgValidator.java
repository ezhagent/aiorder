package com.example.weborder.agent.tool;

import com.example.weborder.agent.AgentErrorType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Deterministic validation of tool arguments against the JSON-Schema subset
 * our tools use: object properties, union types with null, string/number/
 * integer/boolean/array/object, enum, minimum/maximum, minItems/maxItems,
 * items, required. Unknown properties are dropped. In coerce mode (used by
 * the repair_invalid_argument recovery skill) numeric strings are converted
 * and out-of-range values clamped instead of rejected.
 */
@Component
@RequiredArgsConstructor
public class ToolArgValidator {

    private final ObjectMapper mapper;

    /** @return sanitized copy of args; throws ToolException(INVALID_TOOL_ARGS) */
    public ObjectNode validate(ObjectNode schema, JsonNode args, boolean coerce) {
        List<String> errors = new ArrayList<>();
        JsonNode input = args == null || args.isNull() ? mapper.createObjectNode() : args;
        if (!input.isObject()) {
            throw new ToolException(AgentErrorType.INVALID_TOOL_ARGS, "arguments must be a JSON object");
        }
        ObjectNode out = validateObject(schema, (ObjectNode) input, coerce, "", errors);
        if (!errors.isEmpty()) {
            throw new ToolException(AgentErrorType.INVALID_TOOL_ARGS, String.join("; ", errors));
        }
        return out;
    }

    private ObjectNode validateObject(ObjectNode schema, ObjectNode input, boolean coerce,
                                      String path, List<String> errors) {
        ObjectNode out = mapper.createObjectNode();
        JsonNode props = schema.path("properties");
        Iterator<String> names = props.fieldNames();
        while (names.hasNext()) {
            String name = names.next();
            JsonNode propSchema = props.get(name);
            JsonNode value = input.get(name);
            if (value == null || value.isNull()) {
                continue;
            }
            JsonNode checked = validateValue((ObjectNode) propSchema, value, coerce,
                    path + name, errors);
            if (checked != null) {
                out.set(name, checked);
            }
        }
        JsonNode required = schema.path("required");
        if (required.isArray()) {
            for (JsonNode req : required) {
                if (!out.has(req.asText())) {
                    errors.add(path + req.asText() + ": required");
                }
            }
        }
        return out;
    }

    private JsonNode validateValue(ObjectNode schema, JsonNode value, boolean coerce,
                                   String path, List<String> errors) {
        String type = primaryType(schema);
        switch (type) {
            case "string" -> {
                if (!value.isTextual()) {
                    if (coerce && value.isValueNode()) {
                        value = mapper.getNodeFactory().textNode(value.asText());
                    } else {
                        errors.add(path + ": expected string");
                        return null;
                    }
                }
                JsonNode allowed = schema.path("enum");
                if (allowed.isArray()) {
                    boolean ok = false;
                    for (JsonNode a : allowed) {
                        if (a.asText().equals(value.asText())) {
                            ok = true;
                            break;
                        }
                    }
                    if (!ok) {
                        errors.add(path + ": must be one of " + allowed);
                        return null;
                    }
                }
                return value;
            }
            case "number", "integer" -> {
                if (!value.isNumber()) {
                    if (coerce && value.isTextual()) {
                        try {
                            double d = Double.parseDouble(value.asText().trim());
                            value = mapper.getNodeFactory().numberNode(d);
                        } catch (NumberFormatException e) {
                            errors.add(path + ": expected " + type);
                            return null;
                        }
                    } else {
                        errors.add(path + ": expected " + type);
                        return null;
                    }
                }
                double d = value.asDouble();
                if (schema.hasNonNull("minimum")) {
                    double min = schema.get("minimum").asDouble();
                    if (d < min) {
                        if (coerce) {
                            d = min;
                        } else {
                            errors.add(path + ": below minimum " + min);
                            return null;
                        }
                    }
                }
                if (schema.hasNonNull("maximum")) {
                    double max = schema.get("maximum").asDouble();
                    if (d > max) {
                        if (coerce) {
                            d = max;
                        } else {
                            errors.add(path + ": above maximum " + max);
                            return null;
                        }
                    }
                }
                return "integer".equals(type)
                        ? mapper.getNodeFactory().numberNode((long) d)
                        : mapper.getNodeFactory().numberNode(d);
            }
            case "boolean" -> {
                if (value.isBoolean()) {
                    return value;
                }
                errors.add(path + ": expected boolean");
                return null;
            }
            case "array" -> {
                if (!value.isArray()) {
                    errors.add(path + ": expected array");
                    return null;
                }
                ArrayNode arr = (ArrayNode) value;
                if (schema.hasNonNull("minItems") && arr.size() < schema.get("minItems").asInt()) {
                    errors.add(path + ": needs at least " + schema.get("minItems").asInt() + " items");
                    return null;
                }
                if (schema.hasNonNull("maxItems") && arr.size() > schema.get("maxItems").asInt()) {
                    if (coerce) {
                        ArrayNode trimmed = mapper.createArrayNode();
                        for (int i = 0; i < schema.get("maxItems").asInt(); i++) {
                            trimmed.add(arr.get(i));
                        }
                        arr = trimmed;
                    } else {
                        errors.add(path + ": more than " + schema.get("maxItems").asInt() + " items");
                        return null;
                    }
                }
                JsonNode itemSchema = schema.path("items");
                if (itemSchema.isObject()) {
                    ArrayNode out = mapper.createArrayNode();
                    for (int i = 0; i < arr.size(); i++) {
                        JsonNode item = validateValue((ObjectNode) itemSchema, arr.get(i), coerce,
                                path + "[" + i + "]", errors);
                        if (item != null) {
                            out.add(item);
                        }
                    }
                    return out;
                }
                return arr;
            }
            case "object" -> {
                if (!value.isObject()) {
                    errors.add(path + ": expected object");
                    return null;
                }
                return validateObject(schema, (ObjectNode) value, coerce, path + ".", errors);
            }
            default -> {
                return value;
            }
        }
    }

    /** first non-null entry of a union type, or the plain type string */
    private String primaryType(ObjectNode schema) {
        JsonNode type = schema.path("type");
        if (type.isTextual()) {
            return type.asText();
        }
        if (type.isArray()) {
            for (JsonNode t : type) {
                if (!"null".equals(t.asText())) {
                    return t.asText();
                }
            }
        }
        return "any";
    }
}
