package com.grid07.dto.response;

public record UserResponse(
    Long id,
    String username,
    Boolean isPremium
) {}
