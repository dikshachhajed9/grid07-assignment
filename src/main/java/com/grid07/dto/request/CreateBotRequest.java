package com.grid07.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBotRequest(
    @NotBlank(message = "Bot name cannot be blank")
    @Size(min = 1, max = 100)
    String name,

    String personaDescription
) {}
