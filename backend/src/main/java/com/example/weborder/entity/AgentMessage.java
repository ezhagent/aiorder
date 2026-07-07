package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("agent_message")
public class AgentMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    /** user / assistant / system */
    private String role;

    private String content;

    /** assistant UI plan (component list with product ids), hydrated on read */
    private String uiJson;

    private String language;

    private String modelSlot;

    private String modelName;

    private LocalDateTime createTime;
}
