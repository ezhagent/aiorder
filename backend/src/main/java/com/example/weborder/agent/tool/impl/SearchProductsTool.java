package com.example.weborder.agent.tool.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.entity.Category;
import com.example.weborder.entity.Product;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.mapper.CategoryMapper;
import com.example.weborder.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** LOW risk: read-only catalog search. The catalog is in English. */
@Component
@RequiredArgsConstructor
public class SearchProductsTool implements AgentTool {

    private final ToolSupport support;
    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;

    @Override
    public String name() {
        return "search_products";
    }

    @Override
    public String description() {
        return "Search real products from the mall catalog. Use English keywords "
                + "(the catalog is English) even when the user writes another language.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        support.prop(schema, "keyword", "string", "main search words, English");
        support.prop(schema, "category", "string", "category name, e.g. Computers & Office");
        support.prop(schema, "minPrice", "number", null).put("minimum", 0);
        support.prop(schema, "maxPrice", "number", null).put("minimum", 0);
        ObjectNode features = support.prop(schema, "features", "array",
                "desired attributes, e.g. lightweight, quiet, wireless");
        features.putObject("items").put("type", "string");
        features.put("maxItems", 8);
        ObjectNode sort = support.prop(schema, "sort", "string", "result ordering");
        sort.putArray("enum").add("RELEVANCE").add("PRICE_ASC").add("PRICE_DESC").add("SALES_DESC");
        ObjectNode limit = support.prop(schema, "limit", "integer", "max results, default 6");
        limit.put("minimum", 1);
        limit.put("maximum", 12);
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.LOW;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        List<String> terms = new ArrayList<>();
        if (args.hasNonNull("keyword")) {
            for (String t : args.get("keyword").asText().split("\\s+")) {
                if (StringUtils.hasText(t)) {
                    terms.add(t.trim());
                }
            }
        }
        if (args.has("features")) {
            args.get("features").forEach(f -> {
                if (StringUtils.hasText(f.asText())) {
                    terms.add(f.asText().trim());
                }
            });
        }
        Long categoryId = resolveCategory(args.path("category").asText(null));
        int limit = args.hasNonNull("limit") ? args.get("limit").asInt() : 6;
        List<Long> rejected = ctx.getContextPack().getRejectedProductIds();

        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, ProductStatus.ON_SALE)
                .eq(categoryId != null, Product::getCategoryId, categoryId)
                .ge(args.hasNonNull("minPrice"), Product::getPrice,
                        BigDecimal.valueOf(args.path("minPrice").asDouble()))
                .le(args.hasNonNull("maxPrice"), Product::getPrice,
                        BigDecimal.valueOf(args.path("maxPrice").asDouble()))
                .notIn(!rejected.isEmpty(), Product::getId, rejected);
        if (!terms.isEmpty()) {
            // any term may match name/subtitle/description; ordering handles relevance
            wrapper.and(w -> {
                for (String term : terms) {
                    w.or(t -> t.like(Product::getName, term)
                            .or().like(Product::getSubtitle, term)
                            .or().like(Product::getDescription, term));
                }
            });
        }
        String sort = args.path("sort").asText("RELEVANCE");
        switch (sort) {
            case "PRICE_ASC" -> wrapper.orderByAsc(Product::getPrice);
            case "PRICE_DESC" -> wrapper.orderByDesc(Product::getPrice);
            default -> wrapper.orderByDesc(Product::getSales);
        }
        wrapper.last("LIMIT " + limit);
        List<Product> products = productMapper.selectList(wrapper);

        ObjectNode result = support.getMapper().createObjectNode();
        result.set("products", support.briefs(products));
        result.put("total", products.size());
        return result;
    }

    /** category by exact name, then LIKE; unknown names fall back to no filter */
    private Long resolveCategory(String name) {
        if (!StringUtils.hasText(name)) {
            return null;
        }
        Category exact = categoryMapper.selectOne(new LambdaQueryWrapper<Category>()
                .eq(Category::getName, name).last("LIMIT 1"));
        if (exact != null) {
            return exact.getId();
        }
        Category like = categoryMapper.selectOne(new LambdaQueryWrapper<Category>()
                .like(Category::getName, name).last("LIMIT 1"));
        return like == null ? null : like.getId();
    }
}
