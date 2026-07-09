package com.example.weborder.agent.tool.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.agent.AgentErrorType;
import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.agent.tool.ToolException;
import com.example.weborder.entity.Product;
import com.example.weborder.entity.Review;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.ReviewMapper;
import com.example.weborder.service.ProductService;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** LOW risk: full public product detail incl. rating summary. */
@Component
@RequiredArgsConstructor
public class GetProductDetailTool implements AgentTool {

    private final ToolSupport support;
    private final ProductService productService;
    private final ReviewMapper reviewMapper;

    @Override
    public String name() {
        return "get_product_detail";
    }

    @Override
    public String description() {
        return "Get the full detail of one on-sale product: description, price, "
                + "stock, rating summary and recent reviews.";
    }

    @Override
    public ObjectNode parametersSchema() {
        ObjectNode schema = support.objectSchema();
        support.prop(schema, "productId", "integer", "id from an earlier tool result");
        support.required(schema, "productId");
        return schema;
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.LOW;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        long productId = args.get("productId").asLong();
        Product product;
        try {
            product = productService.storeDetail(productId);
        } catch (BusinessException e) {
            throw new ToolException(AgentErrorType.TOOL_EXECUTION_ERROR,
                    "product " + productId + " not found or not on sale", e);
        }
        ObjectNode result = support.brief(product);
        result.put("description", ToolSupport.truncate(product.getDescription(), 500));
        ObjectNode specs = result.putObject("specs");
        support.specs(List.of(productId)).getOrDefault(productId, java.util.Map.of())
                .forEach(specs::put);
        List<Review> reviews = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getProductId, productId)
                .eq(Review::getStatus, 1)
                .orderByDesc(Review::getId)
                .last("LIMIT 3"));
        Double rating = support.ratings(List.of(productId)).get(productId);
        if (rating == null) {
            result.putNull("rating");
        } else {
            result.put("rating", Math.round(rating * 10) / 10.0);
        }
        ArrayNode reviewArr = result.putArray("recentReviews");
        for (Review review : reviews) {
            ObjectNode r = reviewArr.addObject();
            r.put("rating", review.getRating());
            r.put("content", ToolSupport.truncate(review.getContent(), 150));
        }
        return result;
    }
}
