package com.example.weborder.agent.tool.impl;

import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.gateway.ChatMessage;
import com.example.weborder.agent.gateway.ChatResult;
import com.example.weborder.agent.gateway.ModelGateway;
import com.example.weborder.agent.runtime.JsonSupport;
import com.example.weborder.agent.runtime.ModelSlotResolver;
import com.example.weborder.agent.runtime.PromptManager;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.agent.tool.ToolException;
import com.example.weborder.entity.Product;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * LOW risk, read-only: the REVIEW_RESEARCHER sub-agent. Answers questions the
 * product description cannot (reputation, real user feedback, review videos
 * and articles) by searching the public web and — when the fourth model slot
 * is configured — asking it to distill the findings. Every finding must cite
 * one of the fetched URLs (validated in code, so the model cannot invent
 * sources); the orchestrator presents them as a SOURCE_LIST linking back to
 * the original sites. Degrades to raw search results when the slot is off.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ResearchProductReviewsTool implements AgentTool {

    private static final int MAX_SOURCES = 8;
    private static final int RESULTS_PER_QUERY = 4;

    private final ToolSupport support;
    private final ProductMapper productMapper;
    private final WebSearchClient searchClient;
    private final ModelSlotResolver slotResolver;
    private final ModelGateway gateway;
    private final PromptManager promptManager;
    private final JsonSupport jsonSupport;

    @Override
    public String name() {
        return "research_product_reviews";
    }

    @Override
    public String description() {
        return "Research a catalog product's reputation on the public web: real "
                + "user feedback, professional reviews, review videos and articles. "
                + "Use when the user asks how a product is rated or what others say "
                + "about it. Returns findings with source URLs to show the user.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        support.prop(schema, "productId", "integer", "id from an earlier tool result");
        ObjectNode question = support.prop(schema, "question", "string",
                "what the user wants to know, e.g. 'is the battery life good?'");
        question.put("maxLength", 200);
        ObjectNode focus = support.prop(schema, "focus", "string",
                "reviews (default) | videos | articles");
        focus.set("enum", support.getMapper().createArrayNode()
                .add("reviews").add("videos").add("articles"));
        support.required(schema, "productId");
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.LOW;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        Product product = productMapper.selectById(args.get("productId").asLong());
        if (product == null || product.getStatus() != ProductStatus.ON_SALE) {
            throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                    "product " + args.get("productId").asLong() + " not found or not on sale");
        }
        String question = args.hasNonNull("question")
                ? WebSearchClient.clean(args.get("question").asText(), 120) : null;
        String focus = args.hasNonNull("focus") ? args.get("focus").asText() : "reviews";

        List<WebSearchClient.SearchResult> sources = collectSources(product, question, focus);
        if (sources.isEmpty()) {
            throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                    "no web sources found for " + product.getName()
                            + "; answer from catalog data (get_product_detail has "
                            + "the mall's own reviews)");
        }

        ObjectNode result = support.getMapper().createObjectNode();
        ObjectNode brief = result.putObject("product");
        brief.put("id", product.getId());
        brief.put("name", product.getName());
        ArrayNode sourceArr = result.putArray("sources");
        for (WebSearchClient.SearchResult s : sources) {
            ObjectNode node = sourceArr.addObject();
            node.put("title", s.title());
            node.put("url", s.url());
            node.put("snippet", s.snippet());
        }

        boolean distilled = distill(ctx, product, question, sources, result);
        result.put("researchModelUsed", distilled);
        if (!distilled) {
            result.put("note", "research model not configured or unavailable - "
                    + "summarize the source snippets yourself and show the links");
        }
        return result;
    }

    /** 1-2 searches shaped by focus + the user's question, deduped by URL */
    private List<WebSearchClient.SearchResult> collectSources(Product product,
                                                              String question, String focus) {
        List<String> queries = new ArrayList<>();
        // exact-phrase quoting keeps generic product words ("pragmatic",
        // "pulse") from matching dictionaries instead of the product
        String name = "\"" + product.getName() + "\"";
        switch (focus) {
            case "videos" -> queries.add(name + " review video");
            case "articles" -> queries.add(name + " in-depth review article");
            default -> queries.add(name + " review user feedback");
        }
        if (question != null && !question.isBlank()) {
            queries.add(name + " " + question);
        }
        List<WebSearchClient.SearchResult> merged = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String query : queries) {
            if (merged.size() >= 3) {
                break; // enough material; stay inside the run's wall clock
            }
            try {
                for (WebSearchClient.SearchResult s : searchClient.search(query, RESULTS_PER_QUERY)) {
                    if (merged.size() < MAX_SOURCES && seen.add(s.url())) {
                        merged.add(s);
                    }
                }
            } catch (ToolException e) {
                log.warn("research search '{}' failed: {}", query, e.getMessage());
            }
        }
        return merged;
    }

    /**
     * Ask the REVIEW_RESEARCHER slot to distill the sources. Findings citing
     * URLs outside the fetched set are dropped — the model cannot invent
     * sources. Any model trouble degrades to the raw sources.
     */
    private boolean distill(AgentToolContext ctx, Product product, String question,
                            List<WebSearchClient.SearchResult> sources, ObjectNode result) {
        var resolved = slotResolver.resolve("REVIEW_RESEARCHER");
        if (resolved.isEmpty()) {
            return false;
        }
        try {
            var slot = resolved.get();
            Map<String, String> vars = new LinkedHashMap<>();
            vars.put("responseLanguage", ctx.getResponseLanguage() == null
                    ? "en-US" : ctx.getResponseLanguage());
            String system = promptManager.render(slot.template(), vars, List.of());

            ObjectNode task = support.getMapper().createObjectNode();
            ObjectNode p = task.putObject("product");
            p.put("name", product.getName());
            p.put("subtitle", product.getSubtitle());
            if (question != null) {
                task.put("question", question);
            }
            ArrayNode taskSources = task.putArray("searchResults");
            for (WebSearchClient.SearchResult s : sources) {
                ObjectNode node = taskSources.addObject();
                node.put("title", s.title());
                node.put("url", s.url());
                node.put("snippet", s.snippet());
            }
            // the distill call runs INSIDE another run's wall clock — cap it
            // well below the provider's own timeout (a slow model degrades to
            // raw sources instead of killing the whole run)
            var provider = slot.provider();
            var capped = new com.example.weborder.entity.AgentModelProvider();
            capped.setBaseUrl(provider.getBaseUrl());
            capped.setApiKeyCiphertext(provider.getApiKeyCiphertext());
            capped.setTimeoutMs(Math.min(provider.getTimeoutMs() == null
                    ? 20000 : provider.getTimeoutMs(), 20000));
            ChatResult chat = gateway.chat(capped, slot.slot(), null,
                    List.of(ChatMessage.system(system),
                            ChatMessage.user("RESEARCH_TASK: " + task)), true);
            ObjectNode verdict = jsonSupport.extractObject(chat.getContent());
            if (verdict == null) {
                return false;
            }
            Set<String> allowedUrls = new HashSet<>();
            sources.forEach(s -> allowedUrls.add(s.url()));
            if (verdict.hasNonNull("summary")) {
                result.put("summary", WebSearchClient.clean(
                        verdict.get("summary").asText(), 600));
            }
            copyCited(verdict.path("findings"), result.putArray("findings"),
                    "sourceUrl", allowedUrls);
            copyCited(verdict.path("videos"), result.putArray("videos"),
                    "url", allowedUrls);
            result.put("confidence", verdict.path("confidence").asText("low"));
            return true;
        } catch (Exception e) {
            log.warn("review researcher unavailable, returning raw sources: {}", e.toString());
            return false;
        }
    }

    /** copy array entries whose cited URL is one of the fetched sources */
    private void copyCited(JsonNode entries, ArrayNode out, String urlField,
                           Set<String> allowedUrls) {
        for (JsonNode entry : entries) {
            if (entry.hasNonNull(urlField) && allowedUrls.contains(entry.get(urlField).asText())
                    && out.size() < MAX_SOURCES) {
                out.add(entry);
            }
        }
    }
}
