package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/** Durable record of a confirmed (or denied/failed) agent-prepared action. */
@Data
@TableName("agent_action_log")
public class AgentActionLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long sessionId;

    private String tokenPrefix;

    private String action;

    private String payloadJson;

    private String resultJson;

    private String safetyDecision;

    /** EXECUTED / DENIED / FAILED */
    private String status;

    private LocalDateTime createTime;
}
