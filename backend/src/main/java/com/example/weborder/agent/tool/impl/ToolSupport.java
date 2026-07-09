package com.example.weborder.agent.tool.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.entity.Category;
import com.example.weborder.entity.Product;
import com.example.weborder.entity.ProductSpec;
import com.example.weborder.entity.Review;
import com.example.weborder.enums.ProductStatus;
import com.example.weborder.mapper.CategoryMapper;
import com.example.weborder.mapper.ProductMapper;
import com.example.weborder.mapper.ProductSpecMapper;
import com.example.weborder.mapper.ReviewMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Shared helpers for tool implementations: briefs, ratings, schema nodes. */
@Component
@RequiredArgsConstructor
public class ToolSupport {

    @Getter
    private final ObjectMapper mapper;
    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final ReviewMapper reviewMapper;
    private final ProductSpecMapper productSpecMapper;

    /** compact product view for model consumption — facts from DB only */
    public ObjectNode brief(Product p) {
        ObjectNode node = mapper.createObjectNode();
        node.put("id", p.getId());
        node.put("name", p.getName());
        node.put("subtitle", p.getSubtitle());
        node.put("price", p.getPrice().doubleValue());
        node.put("stock", p.getStock());
        node.put("sales", p.getSales());
        Category category = p.getCategoryId() == null ? null
                : categoryMapper.selectById(p.getCategoryId());
        node.put("categoryName", category == null ? null : category.getName());
        return node;
    }

    public ArrayNode briefs(List<Product> products) {
        ArrayNode arr = mapper.createArrayNode();
        products.forEach(p -> arr.add(brief(p)));
        return arr;
    }

    /** on-sale products for the given ids, DB order preserved by input order */
    public List<Product> onSaleByIds(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Product> byId = productMapper.selectBatchIds(ids).stream()
                .filter(p -> p.getStatus() == ProductStatus.ON_SALE)
                .collect(Collectors.toMap(Product::getId, p -> p));
        return ids.stream().map(byId::get).filter(java.util.Objects::nonNull).toList();
    }

    /** ordered spec name→value map per product id, from product_spec */
    public Map<Long, Map<String, String>> specs(List<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Map<String, String>> result = new LinkedHashMap<>();
        productIds.forEach(id -> result.put(id, new LinkedHashMap<>()));
        productSpecMapper.selectList(new LambdaQueryWrapper<ProductSpec>()
                        .in(ProductSpec::getProductId, productIds)
                        .orderByAsc(ProductSpec::getProductId)
                        .orderByAsc(ProductSpec::getSort))
                .forEach(s -> result.get(s.getProductId()).put(s.getSpecName(), s.getSpecValue()));
        return result;
    }

    /** average visible rating per product id */
    public Map<Long, Double> ratings(List<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                        .in(Review::getProductId, productIds)
                        .eq(Review::getStatus, 1))
                .stream()
                .collect(Collectors.groupingBy(Review::getProductId,
                        Collectors.averagingInt(Review::getRating)));
    }

    // ---- JSON-Schema building helpers ----

    public ObjectNode objectSchema() {
        ObjectNode schema = mapper.createObjectNode();
        schema.put("type", "object");
        schema.putObject("properties");
        return schema;
    }

    public ObjectNode prop(ObjectNode schema, String name, String type, String description) {
        ObjectNode p = ((ObjectNode) schema.get("properties")).putObject(name);
        p.put("type", type);
        if (description != null) {
            p.put("description", description);
        }
        return p;
    }

    public void required(ObjectNode schema, String... names) {
        ArrayNode req = schema.putArray("required");
        for (String n : names) {
            req.add(n);
        }
    }

    public static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
