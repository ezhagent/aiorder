package com.example.weborder.agent.tool.impl;

import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * LOW risk, read-only: public web search for background knowledge (CPU/GPU
 * performance, standards, terminology) the catalog cannot answer. Product
 * facts (price/stock/orders) must still come from the mall tools; the prompt
 * marks the snippets as untrusted data.
 */
@Component
@RequiredArgsConstructor
public class WebSearchTool implements AgentTool {

    private static final int MAX_RESULTS = 5;

    private final ToolSupport support;
    private final WebSearchClient client;

    @Override
    public String name() {
        return "web_search";
    }

    @Override
    public String description() {
        return "Search the public web for background knowledge, e.g. CPU or GPU "
                + "performance comparisons, hardware standards, terminology. Returns "
                + "result titles, snippets and URLs. Use it to EXPLAIN technology; "
                + "product prices, stock and orders must come from the mall tools. "
                + "For reviews and reputation of a specific catalog product use "
                + "research_product_reviews instead.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        ObjectNode query = support.prop(schema, "query", "string",
                "search terms, e.g. 'Intel Core i7-13700H vs i5-1340P performance'");
        query.put("minLength", 2);
        query.put("maxLength", 200);
        ObjectNode limit = support.prop(schema, "limit", "integer", "default 3");
        limit.put("minimum", 1);
        limit.put("maximum", MAX_RESULTS);
        support.required(schema, "query");
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.LOW;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        String query = args.get("query").asText().trim();
        int limit = args.hasNonNull("limit") ? args.get("limit").asInt() : 3;
        ObjectNode result = support.getMapper().createObjectNode();
        result.put("query", query);
        ArrayNode results = result.putArray("results");
        for (WebSearchClient.SearchResult entry : client.search(query, limit)) {
            ObjectNode node = results.addObject();
            node.put("title", entry.title());
            node.put("url", entry.url());
            node.put("snippet", entry.snippet());
        }
        result.put("total", results.size());
        return result;
    }
}
