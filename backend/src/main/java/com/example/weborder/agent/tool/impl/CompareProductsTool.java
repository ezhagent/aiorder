package com.example.weborder.agent.tool.impl;

import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.entity.Product;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** LOW risk: read-only comparison of 2-6 catalog products. */
@Component
@RequiredArgsConstructor
public class CompareProductsTool implements AgentTool {

    /** dimensions backed by real columns; anything else is qualitative */
    private static final List<String> DEFAULT_DIMENSIONS =
            List.of("price", "stock", "sales", "rating", "category");

    private final ToolSupport support;

    @Override
    public String name() {
        return "compare_products";
    }

    @Override
    public String description() {
        return "Compare 2 to 6 products by id. Returns structured cells for "
                + "price/stock/sales/rating/category plus every specification row "
                + "(CPU, RAM, weight, ...) stored for these products.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        ObjectNode ids = support.prop(schema, "productIds", "array",
                "ids returned by earlier tool calls");
        ids.putObject("items").put("type", "integer");
        ids.put("minItems", 2);
        ids.put("maxItems", 6);
        ObjectNode dims = support.prop(schema, "dimensions", "array",
                "requested comparison dimensions");
        dims.putObject("items").put("type", "string");
        dims.put("maxItems", 8);
        support.required(schema, "productIds");
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.LOW;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        List<Long> requested = new ArrayList<>();
        args.get("productIds").forEach(n -> requested.add(n.asLong()));
        List<Product> products = support.onSaleByIds(requested);
        List<Long> foundIds = products.stream().map(Product::getId).toList();
        Map<Long, Double> ratings = support.ratings(foundIds);
        Map<Long, Map<String, String>> specs = support.specs(foundIds);

        // rows: the DB-column dimensions, then every spec name any product has
        // (in stored order); an explicit dimensions arg keeps only matching
        // spec rows plus the requested base dimensions
        List<String> requestedDims = new ArrayList<>();
        if (args.has("dimensions")) {
            args.get("dimensions").forEach(d -> requestedDims.add(d.asText().toLowerCase()));
        }
        List<String> dimensions = new ArrayList<>(DEFAULT_DIMENSIONS);
        for (Map<String, String> productSpecs : specs.values()) {
            for (String specName : productSpecs.keySet()) {
                boolean wanted = requestedDims.isEmpty() || requestedDims.stream()
                        .anyMatch(r -> specName.toLowerCase().contains(r)
                                || r.contains(specName.toLowerCase()));
                if (wanted && !dimensions.contains(specName)) {
                    dimensions.add(specName);
                }
            }
        }

        ObjectNode result = support.getMapper().createObjectNode();
        result.set("products", support.briefs(products));
        ArrayNode dims = result.putArray("dimensions");
        dimensions.forEach(dims::add);
        ObjectNode cells = result.putObject("cells");
        for (Product p : products) {
            ObjectNode row = cells.putObject(String.valueOf(p.getId()));
            row.put("price", p.getPrice().doubleValue());
            row.put("stock", p.getStock());
            row.put("sales", p.getSales());
            Double rating = ratings.get(p.getId());
            if (rating == null) {
                row.putNull("rating");
            } else {
                row.put("rating", Math.round(rating * 10) / 10.0);
            }
            row.put("category", support.brief(p).path("categoryName").asText(null));
            specs.getOrDefault(p.getId(), Map.of())
                    .forEach((name, value) -> {
                        if (dimensions.contains(name)) {
                            row.put(name, value);
                        }
                    });
        }
        ArrayNode missing = result.putArray("missingIds");
        requested.stream()
                .filter(id -> products.stream().noneMatch(p -> p.getId().equals(id)))
                .forEach(missing::add);
        return result;
    }
}
