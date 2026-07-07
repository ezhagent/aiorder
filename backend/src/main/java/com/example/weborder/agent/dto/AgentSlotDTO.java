package com.example.weborder.agent.dto;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class AgentSlotDTO {

    private Long providerId;

    private String modelName;

    private Long promptTemplateId;

    private BigDecimal temperature;

    private Integer maxTokens;

    private Integer supportsTools;

    private Integer supportsStructuredOutput;

    private Integer enabled;
}
