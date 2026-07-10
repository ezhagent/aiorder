package com.example.weborder.agent.runtime;

import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.impl.CompareProductsTool;
import com.example.weborder.agent.tool.impl.ToolSupport;
import com.example.weborder.entity.Product;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

/**
 * Turns a model UI plan into render-ready components. Every product fact is
 * re-read from MySQL here; product ids not seen in this run's tool results
 * (or pinned in the session) are dropped. The model never controls prices,
 * names, stock or images. See docs/agent/tool-contracts.md (result verification).
 */
@Component
@RequiredArgsConstructor
public class UiProtocolAssembler {

    private final ToolSupport support;
    private final CompareProductsTool compareTool;
    private final ObjectMapper mapper;
    private final MessageSource messageSource;

    /**
     * @param allowedIds    product ids legitimately referenced this run
     * @param allowedUrls   web URLs from this run's tool results; null = trust
     *                      the plan (state rebuild of an already-validated plan)
     * @param actionResults prepare-tool results to append as confirm components
     */
    public ArrayNode hydrate(JsonNode uiPlan, Set<Long> allowedIds, Set<String> allowedUrls,
                             List<JsonNode> actionResults, AgentToolContext toolContext) {
        ArrayNode components = mapper.createArrayNode();
        JsonNode planComponents = uiPlan == null ? null : uiPlan.path("components");
        if (planComponents != null && planComponents.isArray()) {
            for (JsonNode component : planComponents) {
                switch (component.path("type").asText("")) {
                    case "COMPARISON_TABLE" -> {
                        List<Long> ids = filterIds(component.path("productIds"), allowedIds);
                        if (ids.size() >= 2) {
                            components.add(comparisonTable(ids, component.path("dimensions"),
                                    toolContext));
                        }
                    }
                    case "PRODUCT_GRID" -> {
                        List<Long> ids = filterIds(component.path("productIds"), allowedIds);
                        if (!ids.isEmpty()) {
                            components.add(productGrid(ids));
                        }
                    }
                    case "SUGGESTED_QUESTIONS" -> {
                        ObjectNode sanitized = suggestedQuestions(component.path("questions"));
                        if (sanitized != null) {
                            components.add(sanitized);
                        }
                    }
                    case "SOURCE_LIST" -> {
                        ObjectNode sanitized = sourceList(component.path("sources"),
                                allowedUrls);
                        if (sanitized != null) {
                            components.add(sanitized);
                        }
                    }
                    default -> {
                        // unknown component types from the model are dropped
                    }
                }
            }
        }
        for (JsonNode actionResult : actionResults) {
            components.add(actionResult);
        }
        return components;
    }

    /** links back to the original sites; only URLs seen in tool results pass */
    private ObjectNode sourceList(JsonNode sources, Set<String> allowedUrls) {
        if (sources == null || !sources.isArray()) {
            return null;
        }
        ObjectNode node = mapper.createObjectNode();
        node.put("type", "SOURCE_LIST");
        ArrayNode out = node.putArray("sources");
        for (JsonNode source : sources) {
            String url = source.path("url").asText("");
            String title = source.path("title").asText("").trim();
            boolean allowed = url.startsWith("http")
                    && (allowedUrls == null || allowedUrls.contains(url));
            if (allowed && out.size() < 8) {
                ObjectNode entry = out.addObject();
                entry.put("title", title.isEmpty() ? url
                        : title.substring(0, Math.min(title.length(), 120)));
                entry.put("url", url);
            }
        }
        return out.isEmpty() ? null : node;
    }

    public ObjectNode productGrid(List<Long> ids) {
        ObjectNode grid = mapper.createObjectNode();
        grid.put("type", "PRODUCT_GRID");
        ArrayNode products = grid.putArray("products");
        List<Product> found = support.onSaleByIds(ids);
        Map<Long, Double> ratings = support.ratings(found.stream().map(Product::getId).toList());
        for (Product product : found) {
            products.add(card(product, ratings.get(product.getId())));
        }
        return grid;
    }

    public ObjectNode suggestedQuestionsFallback(Locale locale) {
        ObjectNode node = mapper.createObjectNode();
        node.put("type", "SUGGESTED_QUESTIONS");
        ArrayNode questions = node.putArray("questions");
        for (int i = 1; i <= 4; i++) {
            questions.add(messageSource.getMessage("agent.suggest." + i, null, locale));
        }
        return node;
    }

    private ObjectNode comparisonTable(List<Long> ids, JsonNode dimensions,
                                       AgentToolContext toolContext) {
        ObjectNode args = mapper.createObjectNode();
        ArrayNode idArr = args.putArray("productIds");
        ids.forEach(idArr::add);
        if (dimensions != null && dimensions.isArray()) {
            args.set("dimensions", dimensions);
        }
        // reuse the read-only compare tool for consistent, DB-fresh cells
        ObjectNode table = compareTool.execute(toolContext, args);
        table.put("type", "COMPARISON_TABLE");
        // frontend also needs images for the header row
        ArrayNode products = mapper.createArrayNode();
        List<Product> found = support.onSaleByIds(ids);
        Map<Long, Double> ratings = support.ratings(found.stream().map(Product::getId).toList());
        for (Product product : found) {
            products.add(card(product, ratings.get(product.getId())));
        }
        table.set("products", products);
        return table;
    }

    private ObjectNode suggestedQuestions(JsonNode questions) {
        if (questions == null || !questions.isArray()) {
            return null;
        }
        ObjectNode node = mapper.createObjectNode();
        node.put("type", "SUGGESTED_QUESTIONS");
        ArrayNode out = node.putArray("questions");
        for (JsonNode q : questions) {
            String text = q.asText("").trim();
            if (!text.isEmpty() && text.length() <= 120 && out.size() < 4) {
                out.add(text);
            }
        }
        return out.isEmpty() ? null : node;
    }

    /** render-ready product card, all fields fresh from the DB */
    private ObjectNode card(Product product, Double rating) {
        ObjectNode card = support.brief(product);
        card.put("image", product.getImage());
        if (rating == null) {
            card.putNull("rating");
        } else {
            card.put("rating", Math.round(rating * 10) / 10.0);
        }
        return card;
    }

    private List<Long> filterIds(JsonNode idsNode, Set<Long> allowedIds) {
        List<Long> ids = new ArrayList<>();
        if (idsNode != null && idsNode.isArray()) {
            for (JsonNode id : idsNode) {
                long value = id.asLong();
                if (allowedIds.contains(value) && !ids.contains(value)) {
                    ids.add(value);
                }
            }
        }
        return ids;
    }
}
