package com.grid07.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "comments",
    indexes = {
        @Index(name = "idx_comment_post", columnList = "post_id"),
        @Index(name = "idx_comment_parent", columnList = "parent_comment_id"),
        @Index(name = "idx_comment_author", columnList = "author_id"),
        @Index(name = "idx_comment_depth", columnList = "post_id, depth_level")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false)
    @NotNull(message = "Post ID is required")
    private Long postId;

    @Column(name = "parent_comment_id")
    private Long parentCommentId;

    @Column(name = "author_id", nullable = false)
    @NotNull(message = "Author ID is required")
    private Long authorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "author_type", nullable = false, length = 10)
    @NotNull(message = "Author type is required")
    private AuthorType authorType;

    @NotBlank(message = "Comment content cannot be blank")
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Min(value = 0, message = "Depth level cannot be negative")
    @Max(value = 20, message = "Depth level cannot exceed 20")
    @Column(name = "depth_level", nullable = false)
    @Builder.Default
    private Integer depthLevel = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
