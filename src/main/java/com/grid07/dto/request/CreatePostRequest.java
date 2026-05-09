package com.grid07.dto.request;

import com.grid07.entity.AuthorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// ─── Create Post Request ──────────────────────────────────────────────────────
public record CreatePostRequest(
    @NotNull(message = "Author ID is required")
    Long authorId,

    @NotNull(message = "Author type is required")
    AuthorType authorType,

    @NotBlank(message = "Content cannot be blank")
    @Size(min = 1, max = 5000, message = "Content must be between 1 and 5000 characters")
    String content
) {}
