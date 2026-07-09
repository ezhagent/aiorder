package com.example.weborder.controller.admin;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.agent.service.AgentAuditService;
import com.example.weborder.common.Result;
import com.example.weborder.entity.AgentActionLog;
import com.example.weborder.entity.AgentAuditAlert;
import com.example.weborder.entity.AgentAuditRun;
import com.example.weborder.mapper.AgentActionLogMapper;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin: Audit & Recovery agent. Read endpoints show the sweeps, alerts and
 * the executed-action log; repairs follow the prepare→confirm loop
 * (safety-reviewed, one-time token). See docs/agent/audit-recovery-design.md.
 */
@RestController
@RequestMapping("/api/admin/agent/audit")
@RequiredArgsConstructor
public class AdminAgentAuditController {

    private final AgentAuditService auditService;
    private final AgentActionLogMapper actionLogMapper;

    @GetMapping("/summary")
    public Result<Map<String, Object>> summary() {
        return Result.success(auditService.summary());
    }

    @GetMapping("/runs")
    public Result<Page<AgentAuditRun>> runs(@RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return Result.success(auditService.runs(page, size));
    }

    @GetMapping("/alerts")
    public Result<Page<AgentAuditAlert>> alerts(@RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size,
                                                @RequestParam(required = false) String status) {
        return Result.success(auditService.alerts(page, size, status));
    }

    /** recent confirmed agent operations, the data the audit verifies against */
    @GetMapping("/actions")
    public Result<Page<AgentActionLog>> actions(@RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size,
                                                @RequestParam(required = false) String action) {
        return Result.success(actionLogMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<AgentActionLog>()
                        .like(StringUtils.hasText(action), AgentActionLog::getAction, action)
                        .orderByDesc(AgentActionLog::getId)));
    }

    @PostMapping("/run-now")
    public Result<AgentAuditRun> runNow() {
        return Result.success(auditService.runAudit("MANUAL"));
    }

    @PostMapping("/alerts/{id}/prepare-repair")
    public Result<Map<String, Object>> prepareRepair(@PathVariable Long id) {
        return Result.success(auditService.prepareRepair(StpUtil.getLoginIdAsLong(), id));
    }

    @PostMapping("/alerts/{id}/repair")
    public Result<Map<String, Object>> repair(@PathVariable Long id,
                                              @RequestBody Map<String, String> body) {
        return Result.success(auditService.executeRepair(
                StpUtil.getLoginIdAsLong(), id, body.get("token")));
    }

    @PostMapping("/alerts/{id}/dismiss")
    public Result<Void> dismiss(@PathVariable Long id) {
        auditService.dismiss(StpUtil.getLoginIdAsLong(), id);
        return Result.success();
    }
}
