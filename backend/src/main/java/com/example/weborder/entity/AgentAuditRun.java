package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/** One audit sweep of the audit & recovery agent (scheduled or manual). */
@Data
@TableName("agent_audit_run")
public class AgentAuditRun {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** SCHEDULE / MANUAL */
    private String triggeredBy;

    private Integer checksRun;

    private Integer entitiesChecked;

    /** new alerts opened by this run */
    private Integer findings;

    private String detailJson;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;
}
