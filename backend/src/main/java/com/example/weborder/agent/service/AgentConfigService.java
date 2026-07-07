package com.example.weborder.agent.service;

import com.example.weborder.agent.dto.AgentFewshotDTO;
import com.example.weborder.agent.dto.AgentPromptDTO;
import com.example.weborder.agent.dto.AgentProviderDTO;
import com.example.weborder.agent.dto.AgentSlotDTO;
import com.example.weborder.agent.vo.AgentProviderVO;
import com.example.weborder.entity.AgentFewshotExample;
import com.example.weborder.entity.AgentModelSlot;
import com.example.weborder.entity.AgentPromptTemplate;
import com.example.weborder.entity.AgentRecoverySkill;
import java.util.List;
import java.util.Map;

public interface AgentConfigService {

    List<AgentProviderVO> listProviders();

    AgentProviderVO createProvider(AgentProviderDTO dto);

    AgentProviderVO updateProvider(Long id, AgentProviderDTO dto);

    void deleteProvider(Long id);

    /** Test Connection button: reachability / auth / generation / tools. */
    Map<String, Object> testProvider(Long id, String modelName);

    List<AgentModelSlot> listSlots();

    AgentModelSlot updateSlot(String slot, AgentSlotDTO dto);

    List<AgentPromptTemplate> listPrompts();

    AgentPromptTemplate createPrompt(AgentPromptDTO dto);

    AgentPromptTemplate updatePrompt(Long id, AgentPromptDTO dto);

    List<AgentFewshotExample> listFewshots(Long promptTemplateId);

    AgentFewshotExample createFewshot(AgentFewshotDTO dto);

    AgentFewshotExample updateFewshot(Long id, AgentFewshotDTO dto);

    void deleteFewshot(Long id);

    List<AgentRecoverySkill> listRecoverySkills();
}
