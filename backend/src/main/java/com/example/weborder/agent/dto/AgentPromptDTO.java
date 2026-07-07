package com.example.weborder.agent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AgentPromptDTO {

    @NotBlank
    private String name;

    @NotBlank
    private String slot;

    private String language = "en";

    @NotBlank
    private String systemPrompt;

    private String outputSchemaJson;

    private Integer enabled = 1;
}
