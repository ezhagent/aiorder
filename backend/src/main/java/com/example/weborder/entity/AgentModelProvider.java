package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("agent_model_provider")
public class AgentModelProvider {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String providerName;

    private String baseUrl;

    /** AES-GCM ciphertext, base64(iv || ct). Never exposed to clients. */
    private String apiKeyCiphertext;

    private String protocol;

    private Integer timeoutMs;

    private Integer enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
