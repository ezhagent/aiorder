package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("agent_session")
public class AgentSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String title;

    private String responseLanguage;

    private String summary;

    /** context pack, see docs/agent/conversation-context-design.md */
    private String stateJson;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
