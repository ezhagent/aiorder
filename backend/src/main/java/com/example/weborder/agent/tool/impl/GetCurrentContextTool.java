package com.example.weborder.agent.tool.impl;

import com.example.weborder.agent.tool.AgentTool;
import com.example.weborder.agent.tool.AgentToolContext;
import com.example.weborder.agent.tool.RiskLevel;
import com.example.weborder.agent.runtime.ContextPack;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** LOW risk: the session's own context pack (pinned/candidate products, constraints). */
@Component
@RequiredArgsConstructor
public class GetCurrentContextTool implements AgentTool {

    private final ToolSupport support;

    @Override
    public String name() {
        return "get_current_context";
    }

    @Override
    public String description() {
        return "Get the current conversation context: pinned products, candidate "
                + "products, active constraints and rejected products.";
    }

    @Override
    public ObjectNode parametersSchema() {
        return support.objectSchema();
    }

    @Override
    public RiskLevel riskLevel() {
        return RiskLevel.LOW;
    }

    @Override
    public ObjectNode execute(AgentToolContext ctx, ObjectNode args) {
        ContextPack pack = ctx.getContextPack();
        ObjectNode result = support.getMapper().createObjectNode();
        result.set("constraints", support.getMapper().valueToTree(pack.getActiveConstraints()));
        result.set("pinnedProducts",
                support.briefs(support.onSaleByIds(pack.getPinnedProductIds())));
        result.set("candidateProducts", support.briefs(support.onSaleByIds(
                pack.getCandidateProductIds().stream().limit(8).toList())));
        ArrayNode rejected = result.putArray("rejectedProductIds");
        pack.getRejectedProductIds().forEach(rejected::add);
        return result;
    }
}
