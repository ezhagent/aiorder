package com.example.weborder.agent.vo;

import java.time.LocalDateTime;
import lombok.Data;

/** Provider for admin display — only a masked key, never the real one. */
@Data
public class AgentProviderVO {

    private Long id;

    private String providerName;

    private String baseUrl;

    /** e.g. "sk-****abcd", empty when no key is stored */
    private String apiKeyMasked;

    private String protocol;

    private Integer timeoutMs;

    private Integer enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
