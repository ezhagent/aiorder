package com.example.weborder.agent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AgentProviderDTO {

    @NotBlank
    private String providerName;

    @NotBlank
    private String baseUrl;

    /** plaintext key; null/blank on update keeps the stored key */
    private String apiKey;

    private String protocol = "CHAT_COMPLETIONS";

    private Integer timeoutMs = 60000;

    private Integer enabled = 1;
}
