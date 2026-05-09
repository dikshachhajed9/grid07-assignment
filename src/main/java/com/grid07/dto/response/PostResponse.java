package com.grid07.dto.response;

import com.grid07.entity.AuthorType;
import java.time.LocalDateTime;

// ─── Post Response ────────────────────────────────────────────────────────────
public record PostResponse(
    Long id,
    Long authorId,
    AuthorType authorType,
    String content,
    LocalDateTime createdAt,
    Long likeCount,
    Long commentCount,
    Long viralityScore
) {}
