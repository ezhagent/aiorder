package com.example.weborder.agent.tool.impl;

import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.tool.ToolException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Shared keyless web search used by web_search and research_product_reviews.
 * Primary engine: DuckDuckGo Lite HTML (mall.agent.web-search-url, tests point
 * it at the mock server). DDG throttles bursts (HTTP 202 bot challenge), so an
 * empty/failed primary falls back to Bing's HTML search, whose redirect links
 * are decoded back to the ORIGINAL site URLs. Results are public web data —
 * callers treat them as untrusted snippets.
 */
@Slf4j
@Component
public class WebSearchClient {

    public record SearchResult(String title, String url, String snippet) {
    }

    private static final String USER_AGENT = "Mozilla/5.0";
    private static final String BING_URL = "https://www.bing.com/search?mkt=en-US&setlang=en&q=";

    private static final Pattern DDG_LINK = Pattern.compile(
            "<a[^>]*rel=\"nofollow\"[^>]*href=\"([^\"]+)\"[^>]*class='result-link'[^>]*>(.*?)</a>",
            Pattern.DOTALL);
    private static final Pattern DDG_SNIPPET = Pattern.compile(
            "class='result-snippet'>(.*?)</td>", Pattern.DOTALL);
    private static final Pattern BING_BLOCK = Pattern.compile(
            "<li class=\"b_algo\".*?</li>", Pattern.DOTALL);
    private static final Pattern BING_LINK = Pattern.compile(
            "<h2[^>]*><a[^>]*href=\"(http[^\"]+)\"[^>]*>(.*?)</a>", Pattern.DOTALL);
    private static final Pattern BING_SNIPPET = Pattern.compile(
            "<p[^>]*>(.*?)</p>", Pattern.DOTALL);

    private final String searchUrl;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public WebSearchClient(
            @Value("${mall.agent.web-search-url:https://lite.duckduckgo.com/lite/}")
            String searchUrl) {
        this.searchUrl = searchUrl;
    }

    /** never shown to shoppers, whatever the engines return */
    private static final List<String> BLOCKED_TERMS = List.of(
            "porn", "xxx", " sex", "casino", "gambl", "betting", "escort", "nsfw",
            "onlyfans", "erotic");
    /** words WE add to research queries — they carry no subject relevance */
    private static final java.util.Set<String> QUERY_NOISE = java.util.Set.of(
            "review", "reviews", "video", "videos", "article", "articles",
            "feedback", "user", "users", "depth", "real", "reader", "readers");

    /**
     * Primary engine, then Bing fallback when it fails or finds nothing.
     * Every engine's output passes the content/relevance filter. Throws
     * ToolException only when every engine is unusable.
     */
    public List<SearchResult> search(String query, int limit) {
        ToolException primaryError = null;
        try {
            List<SearchResult> results = filter(query, searchDdg(query, limit));
            if (!results.isEmpty()) {
                return results;
            }
        } catch (ToolException e) {
            primaryError = e;
            log.warn("primary web search failed for '{}': {}", query, e.getMessage());
        }
        try {
            return filter(query, searchBing(query, limit));
        } catch (ToolException e) {
            throw primaryError != null ? primaryError : e;
        }
    }

    /**
     * Keyless HTML endpoints attract SEO spam: drop blocked content outright
     * and require the query's subject to actually appear in the result — an
     * off-topic hit is worse than no hit for a shopping UI. A quoted phrase
     * in the query (research queries quote the product name) must appear
     * verbatim; otherwise subject tokens match on word boundaries ("book"
     * must not match "facebook").
     */
    private List<SearchResult> filter(String query, List<SearchResult> results) {
        List<String> phrases = new ArrayList<>();
        Matcher quoted = Pattern.compile("\"([^\"]{3,})\"").matcher(query);
        while (quoted.find()) {
            phrases.add(quoted.group(1).toLowerCase());
        }
        List<Pattern> tokens = new ArrayList<>();
        for (String t : query.toLowerCase().split("[^\\p{L}\\p{N}]+")) {
            if (t.length() >= 4 && !QUERY_NOISE.contains(t)) {
                tokens.add(Pattern.compile("\\b" + Pattern.quote(t) + "\\b"));
            }
        }
        List<SearchResult> kept = new ArrayList<>();
        for (SearchResult r : results) {
            String hay = (r.title() + " " + r.snippet() + " " + r.url()).toLowerCase();
            boolean blocked = BLOCKED_TERMS.stream().anyMatch(hay::contains);
            boolean relevant;
            if (!phrases.isEmpty()) {
                relevant = phrases.stream().anyMatch(hay::contains);
            } else {
                relevant = tokens.isEmpty()
                        || tokens.stream().anyMatch(p -> p.matcher(hay).find());
            }
            if (!blocked && relevant) {
                kept.add(r);
            }
        }
        if (kept.size() < results.size()) {
            log.info("web search filter dropped {} of {} results for '{}'",
                    results.size() - kept.size(), results.size(), query);
        }
        return kept;
    }

    private List<SearchResult> searchDdg(String query, int limit) {
        String html = fetch(searchUrl + (searchUrl.contains("?") ? "&" : "?")
                + "q=" + URLEncoder.encode(query, StandardCharsets.UTF_8));
        List<SearchResult> results = new ArrayList<>();
        Matcher links = DDG_LINK.matcher(html);
        Matcher snippets = DDG_SNIPPET.matcher(html);
        while (results.size() < limit && links.find()) {
            results.add(new SearchResult(
                    clean(links.group(2), 120),
                    resolveDdgUrl(links.group(1)),
                    snippets.find() ? clean(snippets.group(1), 300) : ""));
        }
        return results;
    }

    private List<SearchResult> searchBing(String query, int limit) {
        String html = fetch(BING_URL + URLEncoder.encode(query, StandardCharsets.UTF_8));
        List<SearchResult> results = new ArrayList<>();
        Matcher blocks = BING_BLOCK.matcher(html);
        while (results.size() < limit && blocks.find()) {
            String block = blocks.group();
            Matcher link = BING_LINK.matcher(block);
            if (!link.find()) {
                continue;
            }
            Matcher snippet = BING_SNIPPET.matcher(block);
            results.add(new SearchResult(
                    clean(link.group(2), 120),
                    resolveBingUrl(link.group(1)),
                    snippet.find() ? clean(snippet.group(1), 300) : ""));
        }
        return results;
    }

    private String fetch(String url) {
        try {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url))
                            .timeout(Duration.ofSeconds(8))
                            .header("User-Agent", USER_AGENT)
                            .header("Accept-Language", "en")
                            .GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            // 202 = DDG's bot challenge — as unusable as any other non-200
            if (response.statusCode() != 200) {
                throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                        "web search unavailable (HTTP " + response.statusCode()
                                + "); answer from catalog data instead");
            }
            return response.body();
        } catch (ToolException e) {
            throw e;
        } catch (Exception e) {
            throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                    "web search unavailable (" + e.getClass().getSimpleName()
                            + "); answer from catalog data instead");
        }
    }

    /** DDG Lite wraps targets as //duckduckgo.com/l/?uddg=<encoded>&rut=… */
    private String resolveDdgUrl(String href) {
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

    /** Bing wraps targets as bing.com/ck/a?…&u=a1<base64url>&… */
    private String resolveBingUrl(String href) {
        String raw = href.replace("&amp;", "&");
        Matcher m = Pattern.compile("[?&]u=a1([^&]+)").matcher(raw);
        if (m.find()) {
            try {
                String value = m.group(1);
                String padded = value + "=".repeat((4 - value.length() % 4) % 4);
                String decoded = new String(Base64.getUrlDecoder().decode(padded),
                        StandardCharsets.UTF_8);
                if (decoded.startsWith("http")) {
                    return decoded;
                }
            } catch (IllegalArgumentException ignored) {
                // fall through to the redirect link — still a working URL
            }
        }
        return raw;
    }

    /** strip tags, unescape common + numeric entities, collapse whitespace */
    static String clean(String html, int max) {
        String text = html.replaceAll("<[^>]+>", "")
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#x27;", "'").replace("&#39;", "'")
                .replace("&nbsp;", " ")
                .replaceAll("&#x?[0-9a-fA-F]{1,6};", " ")
                .replaceAll("\\s+", " ").trim();
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }
}
