package com.example.weborder.agent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.agent.dto.AgentFewshotDTO;
import com.example.weborder.agent.dto.AgentPromptDTO;
import com.example.weborder.agent.dto.AgentProviderDTO;
import com.example.weborder.agent.dto.AgentSlotDTO;
import com.example.weborder.agent.gateway.ModelGateway;
import com.example.weborder.agent.service.AgentConfigService;
import com.example.weborder.agent.service.ApiKeyCrypto;
import com.example.weborder.agent.vo.AgentProviderVO;
import com.example.weborder.entity.AgentFewshotExample;
import com.example.weborder.entity.AgentModelProvider;
import com.example.weborder.entity.AgentModelSlot;
import com.example.weborder.entity.AgentPromptTemplate;
import com.example.weborder.entity.AgentRecoverySkill;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.AgentFewshotExampleMapper;
import com.example.weborder.mapper.AgentModelProviderMapper;
import com.example.weborder.mapper.AgentModelSlotMapper;
import com.example.weborder.mapper.AgentPromptTemplateMapper;
import com.example.weborder.mapper.AgentRecoverySkillMapper;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AgentConfigServiceImpl implements AgentConfigService {

    private final AgentModelProviderMapper providerMapper;
    private final AgentModelSlotMapper slotMapper;
    private final AgentPromptTemplateMapper promptMapper;
    private final AgentFewshotExampleMapper fewshotMapper;
    private final AgentRecoverySkillMapper skillMapper;
    private final ApiKeyCrypto crypto;
    private final ModelGateway gateway;

    @Override
    public List<AgentProviderVO> listProviders() {
        return providerMapper.selectList(
                        new LambdaQueryWrapper<AgentModelProvider>()
                                .orderByAsc(AgentModelProvider::getId))
                .stream().map(this::toVo).toList();
    }

    @Override
    public AgentProviderVO createProvider(AgentProviderDTO dto) {
        AgentModelProvider provider = new AgentModelProvider();
        applyProviderDto(provider, dto);
        providerMapper.insert(provider);
        return toVo(provider);
    }

    @Override
    public AgentProviderVO updateProvider(Long id, AgentProviderDTO dto) {
        AgentModelProvider provider = providerOrThrow(id);
        applyProviderDto(provider, dto);
        providerMapper.updateById(provider);
        return toVo(provider);
    }

    @Override
    public void deleteProvider(Long id) {
        providerOrThrow(id);
        long used = slotMapper.selectCount(
                new LambdaQueryWrapper<AgentModelSlot>().eq(AgentModelSlot::getProviderId, id));
        if (used > 0) {
            throw new BusinessException("error.agent.provider.inuse");
        }
        providerMapper.deleteById(id);
    }

    @Override
    public Map<String, Object> testProvider(Long id, String modelName) {
        AgentModelProvider provider = providerOrThrow(id);
        if (!StringUtils.hasText(modelName)) {
            throw new BusinessException("error.agent.model.required");
        }
        return gateway.testConnection(provider, modelName);
    }

    @Override
    public List<AgentModelSlot> listSlots() {
        return slotMapper.selectList(
                new LambdaQueryWrapper<AgentModelSlot>().orderByAsc(AgentModelSlot::getId));
    }

    @Override
    public AgentModelSlot updateSlot(String slot, AgentSlotDTO dto) {
        AgentModelSlot entity = slotMapper.selectOne(
                new LambdaQueryWrapper<AgentModelSlot>().eq(AgentModelSlot::getSlot, slot));
        if (entity == null) {
            throw new BusinessException("error.agent.slot.notfound");
        }
        if (dto.getProviderId() != null) {
            providerOrThrow(dto.getProviderId());
            entity.setProviderId(dto.getProviderId());
        }
        if (dto.getModelName() != null) {
            entity.setModelName(dto.getModelName());
        }
        if (dto.getPromptTemplateId() != null) {
            promptOrThrow(dto.getPromptTemplateId());
            entity.setPromptTemplateId(dto.getPromptTemplateId());
        }
        if (dto.getTemperature() != null) {
            entity.setTemperature(dto.getTemperature());
        }
        if (dto.getMaxTokens() != null) {
            entity.setMaxTokens(dto.getMaxTokens());
        }
        if (dto.getSupportsTools() != null) {
            entity.setSupportsTools(dto.getSupportsTools());
        }
        if (dto.getSupportsStructuredOutput() != null) {
            entity.setSupportsStructuredOutput(dto.getSupportsStructuredOutput());
        }
        if (dto.getEnabled() != null) {
            if (dto.getEnabled() == 1
                    && (entity.getProviderId() == null || !StringUtils.hasText(entity.getModelName()))) {
                throw new BusinessException("error.agent.slot.incomplete");
            }
            entity.setEnabled(dto.getEnabled());
        }
        slotMapper.updateById(entity);
        return entity;
    }

    @Override
    public List<AgentPromptTemplate> listPrompts() {
        return promptMapper.selectList(
                new LambdaQueryWrapper<AgentPromptTemplate>().orderByAsc(AgentPromptTemplate::getId));
    }

    @Override
    public AgentPromptTemplate createPrompt(AgentPromptDTO dto) {
        AgentPromptTemplate template = new AgentPromptTemplate();
        applyPromptDto(template, dto);
        template.setVersion(1);
        promptMapper.insert(template);
        return template;
    }

    @Override
    public AgentPromptTemplate updatePrompt(Long id, AgentPromptDTO dto) {
        AgentPromptTemplate template = promptOrThrow(id);
        applyPromptDto(template, dto);
        template.setVersion(template.getVersion() == null ? 1 : template.getVersion() + 1);
        promptMapper.updateById(template);
        return template;
    }

    @Override
    public List<AgentFewshotExample> listFewshots(Long promptTemplateId) {
        return fewshotMapper.selectList(new LambdaQueryWrapper<AgentFewshotExample>()
                .eq(promptTemplateId != null,
                        AgentFewshotExample::getPromptTemplateId, promptTemplateId)
                .orderByAsc(AgentFewshotExample::getId));
    }

    @Override
    public AgentFewshotExample createFewshot(AgentFewshotDTO dto) {
        promptOrThrow(dto.getPromptTemplateId());
        AgentFewshotExample example = new AgentFewshotExample();
        applyFewshotDto(example, dto);
        fewshotMapper.insert(example);
        return example;
    }

    @Override
    public AgentFewshotExample updateFewshot(Long id, AgentFewshotDTO dto) {
        AgentFewshotExample example = fewshotMapper.selectById(id);
        if (example == null) {
            throw new BusinessException("error.agent.fewshot.notfound");
        }
        promptOrThrow(dto.getPromptTemplateId());
        applyFewshotDto(example, dto);
        fewshotMapper.updateById(example);
        return example;
    }

    @Override
    public void deleteFewshot(Long id) {
        if (fewshotMapper.selectById(id) == null) {
            throw new BusinessException("error.agent.fewshot.notfound");
        }
        fewshotMapper.deleteById(id);
    }

    @Override
    public List<AgentRecoverySkill> listRecoverySkills() {
        return skillMapper.selectList(
                new LambdaQueryWrapper<AgentRecoverySkill>().orderByAsc(AgentRecoverySkill::getId));
    }

    private void applyProviderDto(AgentModelProvider provider, AgentProviderDTO dto) {
        provider.setProviderName(dto.getProviderName());
        provider.setBaseUrl(dto.getBaseUrl().trim());
        provider.setProtocol(StringUtils.hasText(dto.getProtocol())
                ? dto.getProtocol() : "CHAT_COMPLETIONS");
        provider.setTimeoutMs(dto.getTimeoutMs() != null ? dto.getTimeoutMs() : 60000);
        provider.setEnabled(dto.getEnabled() != null ? dto.getEnabled() : 1);
        // blank key on update keeps the stored one
        if (StringUtils.hasText(dto.getApiKey())) {
            provider.setApiKeyCiphertext(crypto.encrypt(dto.getApiKey().trim()));
        }
    }

    private void applyPromptDto(AgentPromptTemplate template, AgentPromptDTO dto) {
        template.setName(dto.getName());
        template.setSlot(dto.getSlot());
        template.setLanguage(dto.getLanguage());
        template.setSystemPrompt(dto.getSystemPrompt());
        template.setOutputSchemaJson(dto.getOutputSchemaJson());
        template.setEnabled(dto.getEnabled() != null ? dto.getEnabled() : 1);
    }

    private void applyFewshotDto(AgentFewshotExample example, AgentFewshotDTO dto) {
        example.setPromptTemplateId(dto.getPromptTemplateId());
        example.setScenario(dto.getScenario());
        example.setUserInput(dto.getUserInput());
        example.setContextJson(dto.getContextJson());
        example.setExpectedToolCallsJson(dto.getExpectedToolCallsJson());
        example.setExpectedOutputJson(dto.getExpectedOutputJson());
        example.setTags(dto.getTags());
        example.setPriority(dto.getPriority() != null ? dto.getPriority() : 0);
        example.setEnabled(dto.getEnabled() != null ? dto.getEnabled() : 1);
    }

    private AgentModelProvider providerOrThrow(Long id) {
        AgentModelProvider provider = providerMapper.selectById(id);
        if (provider == null) {
            throw new BusinessException("error.agent.provider.notfound");
        }
        return provider;
    }

    private AgentPromptTemplate promptOrThrow(Long id) {
        AgentPromptTemplate template = promptMapper.selectById(id);
        if (template == null) {
            throw new BusinessException("error.agent.template.notfound");
        }
        return template;
    }

    private AgentProviderVO toVo(AgentModelProvider provider) {
        AgentProviderVO vo = new AgentProviderVO();
        vo.setId(provider.getId());
        vo.setProviderName(provider.getProviderName());
        vo.setBaseUrl(provider.getBaseUrl());
        // one undecryptable key (AGENT_MASTER_KEY changed?) must not 500 the
        // whole provider list — surface it so the admin re-enters the key
        String masked;
        try {
            masked = StringUtils.hasText(provider.getApiKeyCiphertext())
                    ? crypto.mask(crypto.decrypt(provider.getApiKeyCiphertext())) : "";
        } catch (Exception e) {
            masked = "!! key unreadable - re-enter it !!";
        }
        vo.setApiKeyMasked(masked);
        vo.setProtocol(provider.getProtocol());
        vo.setTimeoutMs(provider.getTimeoutMs());
        vo.setEnabled(provider.getEnabled());
        vo.setCreateTime(provider.getCreateTime());
        vo.setUpdateTime(provider.getUpdateTime());
        return vo;
    }
}
