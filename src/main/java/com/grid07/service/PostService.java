package com.grid07.service;

import com.grid07.dto.request.CreatePostRequest;
import com.grid07.dto.request.LikePostRequest;
import com.grid07.dto.response.LikeResponse;
import com.grid07.dto.response.PostResponse;
import com.grid07.entity.AuthorType;
import com.grid07.entity.Post;
import com.grid07.entity.PostLike;
import com.grid07.entity.User;
import com.grid07.exception.DuplicateResourceException;
import com.grid07.exception.ResourceNotFoundException;
import com.grid07.repository.CommentRepository;
import com.grid07.repository.PostLikeRepository;
import com.grid07.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class PostService {

    private final PostRepository      postRepository;
    private final PostLikeRepository  postLikeRepository;
    private final CommentRepository   commentRepository;
    private final UserService         userService;
    private final ViralityService     viralityService;

    // ── Create Post ────────────────────────────────────────────────────────────

    @Transactional
    public PostResponse createPost(CreatePostRequest req) {
        // Validate author exists
        if (req.authorType() == AuthorType.USER) {
            userService.findOrThrow(req.authorId());
        }

        Post post = Post.builder()
                .authorId(req.authorId())
                .authorType(req.authorType())
                .content(req.content())
                .build();
        post = postRepository.save(post);
        log.info("Post created id={} by {}:{}", post.getId(), req.authorType(), req.authorId());
        return toResponse(post);
    }

    // ── Like Post ──────────────────────────────────────────────────────────────

    /**
     * Like a post. Only human users can like.
     * Increments virality score by +20 in Redis atomically.
     * Persists like to PostgreSQL.
     *
     * Note: Redis is updated AFTER DB write succeeds to keep DB as source of truth.
     */
    @Transactional
    public LikeResponse likePost(Long postId, LikePostRequest req) {
        Post post = findOrThrow(postId);
        User user = userService.findOrThrow(req.userId());

        if (postLikeRepository.existsByPostIdAndUserId(postId, req.userId())) {
            throw new DuplicateResourceException("User " + req.userId() + " already liked post " + postId);
        }

        PostLike like = PostLike.builder()
                .postId(postId)
                .userId(req.userId())
                .build();
        like = postLikeRepository.save(like);

        // Update virality in Redis — +20 for human like
        viralityService.incrementForHumanLike(postId);

        long totalLikes = postLikeRepository.countByPostId(postId);
        log.info("Post {} liked by user {}. Total likes: {}", postId, req.userId(), totalLikes);

        return new LikeResponse(like.getId(), postId, req.userId(), like.getCreatedAt(), totalLikes);
    }

    // ── Read ───────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public PostResponse getPost(Long postId) {
        return toResponse(findOrThrow(postId));
    }

    @Transactional(readOnly = true)
    public List<PostResponse> getAllPosts() {
        return postRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Post findOrThrow(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found: " + postId));
    }

    // ── Mapper ─────────────────────────────────────────────────────────────────

    private PostResponse toResponse(Post p) {
        long likeCount    = postLikeRepository.countByPostId(p.getId());
        long commentCount = commentRepository.countByPostIdAndAuthorType(p.getId(), AuthorType.BOT)
                          + commentRepository.countByPostIdAndAuthorType(p.getId(), AuthorType.USER);
        long virality     = viralityService.getViralityScore(p.getId());
        return new PostResponse(
                p.getId(), p.getAuthorId(), p.getAuthorType(),
                p.getContent(), p.getCreatedAt(),
                likeCount, commentCount, virality);
    }
}
