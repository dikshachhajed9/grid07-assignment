package com.grid07.dto.response;

import java.time.LocalDateTime;

public record LikeResponse(
    Long id,
    Long postId,
    Long userId,
    LocalDateTime createdAt,
    Long totalLikes
) {}
