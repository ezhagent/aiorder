package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("agent_model_slot")
public class AgentModelSlot {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** ORCHESTRATOR / SAFETY_GUARDIAN / RECOVERY_MANAGER */
    private String slot;

    private Long providerId;

    private String modelName;

    private Long promptTemplateId;

    private BigDecimal temperature;

    private Integer maxTokens;

    private Integer supportsTools;

    private Integer supportsStructuredOutput;

    private Integer enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
