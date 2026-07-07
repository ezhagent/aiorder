package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("agent_recovery_skill")
public class AgentRecoverySkill {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String skillName;

    private String triggerErrorType;

    private String description;

    private String configJson;

    private Integer priority;

    private Integer enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
