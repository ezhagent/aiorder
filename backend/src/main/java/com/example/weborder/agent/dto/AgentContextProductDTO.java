package com.example.weborder.agent.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** "Add to Agent" request from product pages. */
@Data
public class AgentContextProductDTO {

    @NotNull(message = "{v.required}")
    private Long productId;

    @Size(max = 50)
    private String sourcePage;
}
