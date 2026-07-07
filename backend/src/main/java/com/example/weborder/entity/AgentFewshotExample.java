package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("agent_fewshot_example")
public class AgentFewshotExample {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long promptTemplateId;

    private String scenario;

    private String userInput;

    private String contextJson;

    private String expectedToolCallsJson;

    private String expectedOutputJson;

    /** comma-separated tags, drives example selection */
    private String tags;

    private Integer priority;

    private Integer enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
