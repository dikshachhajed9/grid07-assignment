package com.grid07.dto.response;

import com.grid07.entity.AuthorType;
import java.time.LocalDateTime;

public record CommentResponse(
    Long id,
    Long postId,
    Long parentCommentId,
    Long authorId,
    AuthorType authorType,
    String content,
    Integer depthLevel,
    LocalDateTime createdAt
) {}
