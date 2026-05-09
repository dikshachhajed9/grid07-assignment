package com.grid07.dto.request;

import jakarta.validation.constraints.NotNull;

public record LikePostRequest(
    @NotNull(message = "User ID is required")
    Long userId
) {}
