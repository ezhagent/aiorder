package com.example.weborder.agent.tool.impl;

import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.agent.tool.ToolException;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * LOW risk, read-only: public web search for background knowledge (CPU/GPU
 * performance, standards, terminology) the catalog cannot answer. Backed by
 * the keyless DuckDuckGo Lite HTML endpoint — no API key, no new dependency.
 * Product facts (price/stock/orders) must still come from the mall tools;
 * the prompt marks the snippets as untrusted data. Endpoint overridable via
 * mall.agent.web-search-url (tests point it at the mock server).
 */
@Component
public class WebSearchTool implements AgentTool {

    private static final int MAX_RESULTS = 5;
    private static final Pattern RESULT_LINK = Pattern.compile(
            "<a[^>]*rel=\"nofollow\"[^>]*href=\"([^\"]+)\"[^>]*class='result-link'[^>]*>(.*?)</a>",
            Pattern.DOTALL);
    private static final Pattern RESULT_SNIPPET = Pattern.compile(
            "class='result-snippet'>(.*?)</td>", Pattern.DOTALL);

    private final ToolSupport support;
    private final String searchUrl;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public WebSearchTool(ToolSupport support,
                         @Value("${mall.agent.web-search-url:https://lite.duckduckgo.com/lite/}")
                         String searchUrl) {
        this.support = support;
        this.searchUrl = searchUrl;
    }

    @Override
    public String name() {
        return "web_search";
    }

    @Override
    public String description() {
        return "Search the public web for background knowledge, e.g. CPU or GPU "
                + "performance comparisons, hardware standards, terminology. Returns "
                + "result titles, snippets and URLs. Use it to EXPLAIN technology; "
                + "product prices, stock and orders must come from the mall tools.";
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
        String html;
        try {
            String url = searchUrl + (searchUrl.contains("?") ? "&" : "?")
                    + "q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url))
                            .timeout(Duration.ofSeconds(8))
                            .header("User-Agent", "Mozilla/5.0 (web-order-mall course project)")
                            .GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                        "web search unavailable (HTTP " + response.statusCode()
                                + "); answer from catalog data instead");
            }
            html = response.body();
        } catch (ToolException e) {
            throw e;
        } catch (Exception e) {
            throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                    "web search unavailable (" + e.getClass().getSimpleName()
                            + "); answer from catalog data instead");
        }

        ObjectNode result = support.getMapper().createObjectNode();
        result.put("query", query);
        ArrayNode results = result.putArray("results");
        Matcher links = RESULT_LINK.matcher(html);
        Matcher snippets = RESULT_SNIPPET.matcher(html);
        while (results.size() < limit && links.find()) {
            ObjectNode entry = results.addObject();
            entry.put("title", clean(links.group(2), 120));
            entry.put("url", resolveUrl(links.group(1)));
            entry.put("snippet", snippets.find() ? clean(snippets.group(1), 300) : "");
        }
        result.put("total", results.size());
        return result;
    }

    /** DDG Lite wraps targets as //duckduckgo.com/l/?uddg=<encoded>&rut=… */
    private String resolveUrl(String href) {
        int uddg = href.indexOf("uddg=");
        if (uddg >= 0) {
            String encoded = href.substring(uddg + 5);
            int amp = encoded.indexOf("&amp;");
            if (amp < 0) {
                amp = encoded.indexOf('&');
            }
            if (amp >= 0) {
                encoded = encoded.substring(0, amp);
            }
            return URLDecoder.decode(encoded, StandardCharsets.UTF_8);
        }
        return href.startsWith("//") ? "https:" + href : href;
    }

    /** strip tags, unescape the common entities, collapse whitespace */
    private String clean(String html, int max) {
        String text = html.replaceAll("<[^>]+>", "")
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#x27;", "'").replace("&#39;", "'")
                .replace("&nbsp;", " ")
                .replaceAll("\\s+", " ").trim();
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }
}
