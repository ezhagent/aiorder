package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("agent_prompt_template")
public class AgentPromptTemplate {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String slot;

    private String language;

    private String systemPrompt;

    private String outputSchemaJson;

    private Integer version;

    private Integer enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
