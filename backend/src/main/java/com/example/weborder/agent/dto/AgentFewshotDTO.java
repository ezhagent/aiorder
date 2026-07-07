package com.example.weborder.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AgentFewshotDTO {

    @NotNull
    private Long promptTemplateId;

    @NotBlank
    private String scenario;

    @NotBlank
    private String userInput;

    private String contextJson;

    private String expectedToolCallsJson;

    private String expectedOutputJson;

    private String tags;

    private Integer priority = 0;

    private Integer enabled = 1;
}
