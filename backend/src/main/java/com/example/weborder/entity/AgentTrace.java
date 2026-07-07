package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("agent_trace")
public class AgentTrace {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private String runId;

    private Integer stepIndex;

    private String modelSlot;

    private String modelName;

    private String toolName;

    private String argumentsJson;

    private String safetyDecision;

    private String executionResultJson;

    private String errorType;

    private String recoverySkill;

    private Integer retryCount;

    private Integer fallbackUsed;

    private Integer latencyMs;

    private Integer success;

    private LocalDateTime createTime;
}
