package com.example.weborder.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.agent.dto.AgentFewshotDTO;
import com.example.weborder.agent.dto.AgentPromptDTO;
import com.example.weborder.agent.dto.AgentProviderDTO;
import com.example.weborder.agent.dto.AgentSlotDTO;
import com.example.weborder.agent.service.AgentConfigService;
import com.example.weborder.agent.vo.AgentProviderVO;
import com.example.weborder.common.Result;
import com.example.weborder.entity.AgentFewshotExample;
import com.example.weborder.entity.AgentModelSlot;
import com.example.weborder.entity.AgentPromptTemplate;
import com.example.weborder.entity.AgentRecoverySkill;
import com.example.weborder.entity.AgentTrace;
import com.example.weborder.mapper.AgentTraceMapper;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin: Agent Settings (providers, slots, prompts, few-shots, traces). */
@RestController
@RequestMapping("/api/admin/agent")
@RequiredArgsConstructor
public class AdminAgentController {

    private final AgentConfigService configService;
    private final AgentTraceMapper traceMapper;

    // ---- providers ----

    @GetMapping("/providers")
    public Result<List<AgentProviderVO>> listProviders() {
        return Result.success(configService.listProviders());
    }

    @PostMapping("/providers")
    public Result<AgentProviderVO> createProvider(@Valid @RequestBody AgentProviderDTO dto) {
        return Result.success(configService.createProvider(dto));
    }

    @PutMapping("/providers/{id}")
    public Result<AgentProviderVO> updateProvider(@PathVariable Long id,
                                                  @Valid @RequestBody AgentProviderDTO dto) {
        return Result.success(configService.updateProvider(id, dto));
    }

    @DeleteMapping("/providers/{id}")
    public Result<Void> deleteProvider(@PathVariable Long id) {
        configService.deleteProvider(id);
        return Result.success();
    }

    @PostMapping("/providers/{id}/test")
    public Result<Map<String, Object>> testProvider(@PathVariable Long id,
                                                    @RequestBody Map<String, String> body) {
        return Result.success(configService.testProvider(id, body.get("modelName")));
    }

    // ---- model slots ----

    @GetMapping("/model-slots")
    public Result<List<AgentModelSlot>> listSlots() {
        return Result.success(configService.listSlots());
    }

    @PutMapping("/model-slots/{slot}")
    public Result<AgentModelSlot> updateSlot(@PathVariable String slot,
                                             @RequestBody AgentSlotDTO dto) {
        return Result.success(configService.updateSlot(slot, dto));
    }

    // ---- prompt templates ----

    @GetMapping("/prompts")
    public Result<List<AgentPromptTemplate>> listPrompts() {
        return Result.success(configService.listPrompts());
    }

    @PostMapping("/prompts")
    public Result<AgentPromptTemplate> createPrompt(@Valid @RequestBody AgentPromptDTO dto) {
        return Result.success(configService.createPrompt(dto));
    }

    @PutMapping("/prompts/{id}")
    public Result<AgentPromptTemplate> updatePrompt(@PathVariable Long id,
                                                    @Valid @RequestBody AgentPromptDTO dto) {
        return Result.success(configService.updatePrompt(id, dto));
    }

    // ---- few-shot examples ----

    @GetMapping("/fewshots")
    public Result<List<AgentFewshotExample>> listFewshots(
            @RequestParam(required = false) Long promptTemplateId) {
        return Result.success(configService.listFewshots(promptTemplateId));
    }

    @PostMapping("/fewshots")
    public Result<AgentFewshotExample> createFewshot(@Valid @RequestBody AgentFewshotDTO dto) {
        return Result.success(configService.createFewshot(dto));
    }

    @PutMapping("/fewshots/{id}")
    public Result<AgentFewshotExample> updateFewshot(@PathVariable Long id,
                                                     @Valid @RequestBody AgentFewshotDTO dto) {
        return Result.success(configService.updateFewshot(id, dto));
    }

    @DeleteMapping("/fewshots/{id}")
    public Result<Void> deleteFewshot(@PathVariable Long id) {
        configService.deleteFewshot(id);
        return Result.success();
    }

    // ---- recovery skills (catalog view) ----

    @GetMapping("/recovery-skills")
    public Result<List<AgentRecoverySkill>> listRecoverySkills() {
        return Result.success(configService.listRecoverySkills());
    }

    // ---- traces ----

    @GetMapping("/traces")
    public Result<Page<AgentTrace>> listTraces(@RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "20") int size,
                                               @RequestParam(required = false) String runId,
                                               @RequestParam(required = false) Long sessionId) {
        Page<AgentTrace> result = traceMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<AgentTrace>()
                        .eq(StringUtils.hasText(runId), AgentTrace::getRunId, runId)
                        .eq(sessionId != null, AgentTrace::getSessionId, sessionId)
                        .orderByDesc(AgentTrace::getId));
        return Result.success(result);
    }
}
