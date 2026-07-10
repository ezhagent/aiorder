package com.example.weborder.agent.runtime;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.entity.AgentFewshotExample;
import com.example.weborder.entity.AgentPromptTemplate;
import com.example.weborder.mapper.AgentFewshotExampleMapper;
import com.example.weborder.mapper.AgentPromptTemplateMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Assembles system prompts from DB templates ({{placeholder}} substitution)
 * and selects few-shot examples by tag. Examples are rendered as a text block
 * inside the system prompt — with native tool calling, message-shaped fake
 * tool-call turns confuse more models than they help.
 */
@Component
@RequiredArgsConstructor
public class PromptManager {

    private static final int MAX_EXAMPLES = 3;

    private final AgentPromptTemplateMapper promptMapper;
    private final AgentFewshotExampleMapper fewshotMapper;

    public AgentPromptTemplate template(Long templateId, String slot) {
        AgentPromptTemplate template = templateId == null
                ? null : promptMapper.selectById(templateId);
        if (template != null && Integer.valueOf(1).equals(template.getEnabled())) {
            return template;
        }
        // fall back to any enabled template for the slot
        return promptMapper.selectOne(new LambdaQueryWrapper<AgentPromptTemplate>()
                .eq(AgentPromptTemplate::getSlot, slot)
                .eq(AgentPromptTemplate::getEnabled, 1)
                .orderByAsc(AgentPromptTemplate::getId)
                .last("LIMIT 1"));
    }

    /** {{key}} substitution + optional few-shot text block */
    public String render(AgentPromptTemplate template, Map<String, String> vars,
                         List<String> intentTags) {
        String prompt = template.getSystemPrompt();
        for (Map.Entry<String, String> var : vars.entrySet()) {
            prompt = prompt.replace("{{" + var.getKey() + "}}", var.getValue() == null
                    ? "" : var.getValue());
        }
        List<AgentFewshotExample> examples = selectExamples(template.getId(), intentTags);
        if (!examples.isEmpty()) {
            StringBuilder sb = new StringBuilder(prompt);
            sb.append("\n\nExamples:\n");
            for (AgentFewshotExample ex : examples) {
                sb.append("- User: ").append(ex.getUserInput()).append('\n');
                if (StringUtils.hasText(ex.getContextJson())) {
                    sb.append("  Context: ").append(ex.getContextJson()).append('\n');
                }
                if (StringUtils.hasText(ex.getExpectedToolCallsJson())) {
                    sb.append("  Correct tool calls: ").append(ex.getExpectedToolCallsJson()).append('\n');
                }
                if (StringUtils.hasText(ex.getExpectedOutputJson())) {
                    sb.append("  Correct final output: ").append(ex.getExpectedOutputJson()).append('\n');
                }
            }
            prompt = sb.toString();
        }
        return prompt;
    }

    /** examples whose tags intersect the intent tags, by priority; generic ones fill up */
    private List<AgentFewshotExample> selectExamples(Long templateId, List<String> intentTags) {
        List<AgentFewshotExample> all = fewshotMapper.selectList(
                new LambdaQueryWrapper<AgentFewshotExample>()
                        .eq(AgentFewshotExample::getPromptTemplateId, templateId)
                        .eq(AgentFewshotExample::getEnabled, 1)
                        .orderByDesc(AgentFewshotExample::getPriority));
        if (intentTags == null || intentTags.isEmpty()) {
            return all.stream().limit(MAX_EXAMPLES).toList();
        }
        List<AgentFewshotExample> selected = new ArrayList<>(all.stream()
                .filter(ex -> {
                    if (!StringUtils.hasText(ex.getTags())) {
                        return false;
                    }
                    for (String tag : ex.getTags().split(",")) {
                        if (intentTags.contains(tag.trim())) {
                            return true;
                        }
                    }
                    return false;
                })
                .limit(MAX_EXAMPLES)
                .toList());
        for (AgentFewshotExample ex : all) {
            if (selected.size() >= MAX_EXAMPLES) {
                break;
            }
            if (!selected.contains(ex)) {
                selected.add(ex);
            }
        }
        return selected;
    }

    /** cheap intent bucketing that drives few-shot selection */
    public List<String> intentTags(String userMessage) {
        String m = userMessage == null ? "" : userMessage.toLowerCase();
        List<String> tags = new ArrayList<>();
        if (m.matches(".*(compare|vs\\b|difference|比较|對比|对比|比べ|違い).*")) {
            tags.add("PRODUCT_COMPARE");
        }
        if (m.matches(".*(order|delivery|shipped|物流|订单|訂單|注文|配送|发货|發貨).*")) {
            tags.add("ORDER_QUERY");
        }
        if (m.matches(".*(buy|checkout|purchase|pay|购买|購買|下单|下單|结算|結算|支付|買う|購入).*")) {
            tags.add("CHECKOUT_PREPARE");
            tags.add("UNSAFE_PAYMENT");
        }
        if (m.matches(".*(cart|购物车|購物車|カート).*")) {
            tags.add("CART_PREPARE");
        }
        if (m.matches(".*(review|rated|rating|reputation|feedback|worth buying"
                + "|评价|口碑|评测|测评|レビュー|評判|クチコミ|口コミ).*")) {
            tags.add("REVIEW_RESEARCH");
        }
        if (tags.isEmpty()) {
            tags.add("PRODUCT_SEARCH");
        }
        return tags;
    }
}
