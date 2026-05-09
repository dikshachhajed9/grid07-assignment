package com.grid07.dto.request;

import com.grid07.entity.AuthorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCommentRequest(
    @NotNull(message = "Author ID is required")
    Long authorId,

    @NotNull(message = "Author type is required")
    AuthorType authorType,

    @NotBlank(message = "Content cannot be blank")
    @Size(min = 1, max = 2000, message = "Content must be between 1 and 2000 characters")
    String content,

    // Optional: parent comment ID for nested replies
    Long parentCommentId,

    // Optional: human user ID for cooldown check (required when authorType = BOT)
    Long targetUserId
) {}
