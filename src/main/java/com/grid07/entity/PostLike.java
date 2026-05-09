package com.grid07.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "post_likes",
    indexes = {
        @Index(name = "idx_post_like_post", columnList = "post_id"),
        @Index(name = "idx_post_like_user", columnList = "user_id")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_post_like", columnNames = {"post_id", "user_id"})
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PostLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false)
    @NotNull(message = "Post ID is required")
    private Long postId;

    @Column(name = "user_id", nullable = false)
    @NotNull(message = "User ID is required")
    private Long userId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
