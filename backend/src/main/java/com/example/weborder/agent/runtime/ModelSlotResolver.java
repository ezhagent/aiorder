package com.example.weborder.agent.runtime;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.entity.AgentModelProvider;
import com.example.weborder.entity.AgentModelSlot;
import com.example.weborder.entity.AgentPromptTemplate;
import com.example.weborder.mapper.AgentModelProviderMapper;
import com.example.weborder.mapper.AgentModelSlotMapper;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Resolves a logical slot to its enabled provider + template, or empty. */
@Component
@RequiredArgsConstructor
public class ModelSlotResolver {

    public record ResolvedSlot(AgentModelSlot slot, AgentModelProvider provider,
                               AgentPromptTemplate template) {
    }

    private final AgentModelSlotMapper slotMapper;
    private final AgentModelProviderMapper providerMapper;
    private final PromptManager promptManager;

    public Optional<ResolvedSlot> resolve(String slotName) {
        AgentModelSlot slot = slotMapper.selectOne(new LambdaQueryWrapper<AgentModelSlot>()
                .eq(AgentModelSlot::getSlot, slotName));
        if (slot == null || !Integer.valueOf(1).equals(slot.getEnabled())
                || slot.getProviderId() == null || !StringUtils.hasText(slot.getModelName())) {
            return Optional.empty();
        }
        AgentModelProvider provider = providerMapper.selectById(slot.getProviderId());
        if (provider == null || !Integer.valueOf(1).equals(provider.getEnabled())) {
            return Optional.empty();
        }
        AgentPromptTemplate template = promptManager.template(slot.getPromptTemplateId(), slotName);
        if (template == null) {
            return Optional.empty();
        }
        return Optional.of(new ResolvedSlot(slot, provider, template));
    }
}
