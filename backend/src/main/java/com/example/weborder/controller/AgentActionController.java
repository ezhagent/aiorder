package com.example.weborder.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.example.weborder.agent.service.AgentActionService;
import com.example.weborder.common.Result;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The user's explicit click on a prepared action. This is the ONLY place an
 * agent-proposed mutation becomes real: one-time token, ownership-checked,
 * executed through the normal business services. See docs/agent/risk-policy.md.
 */
@RestController
@RequestMapping("/api/agent/actions")
@RequiredArgsConstructor
public class AgentActionController {

    private final AgentActionService actionService;

    @PostMapping("/{token}/confirm")
    public Result<Map<String, Object>> confirm(@PathVariable String token) {
        return Result.success(actionService.confirm(StpUtil.getLoginIdAsLong(), token));
    }

    @PostMapping("/{token}/cancel")
    public Result<Void> cancel(@PathVariable String token) {
        actionService.cancel(StpUtil.getLoginIdAsLong(), token);
        return Result.success();
    }
}
