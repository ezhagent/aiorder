package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/** A discrepancy found by the audit agent, with a machine-readable fix plan. */
@Data
@TableName("agent_audit_alert")
public class AgentAuditAlert {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long auditRunId;

    private String checkName;

    /** LOW / MEDIUM / HIGH */
    private String severity;

    /** ORDER / ORDER_ITEM / CART / PRODUCT / ACTION_LOG */
    private String entityType;

    private Long entityId;

    private String expectedJson;

    private String actualJson;

    private String proposedFixJson;

    /** OPEN / REPAIRED / DISMISSED / STALE */
    private String status;

    private String safetyDecision;

    private Long resolvedBy;

    private String resolutionJson;

    private LocalDateTime createTime;

    private LocalDateTime resolveTime;
}
