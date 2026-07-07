package com.example.weborder.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** A user message posted to an agent session. */
@Data
public class AgentChatDTO {

    @NotBlank(message = "{v.required}")
    @Size(max = 2000, message = "{v.maxlength}")
    private String text;

    /** explicit response-language preference, e.g. "ja-JP" (optional) */
    private String preferredLanguage;

    /** current UI locale of the frontend, e.g. "zh" (optional) */
    private String uiLocale;
}
