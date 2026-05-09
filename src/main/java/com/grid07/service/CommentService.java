package com.grid07.service;

import com.grid07.dto.request.CreateCommentRequest;
import com.grid07.dto.response.CommentResponse;
import com.grid07.entity.AuthorType;
import com.grid07.entity.Bot;
import com.grid07.entity.Comment;
import com.grid07.entity.Post;
import com.grid07.entity.User;
import com.grid07.exception.BadRequestException;
import com.grid07.exception.ResourceNotFoundException;
import com.grid07.repository.CommentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommentService {

    private final CommentRepository  commentRepository;
    private final PostService        postService;
    private final UserService        userService;
    private final BotService         botService;
    private final GuardrailService   guardrailService;
    private final ViralityService    viralityService;
    private final NotificationService notificationService;

    /**
     * Add a comment to a post.
     *
     * For BOT comments:
     *   1. Run all three guardrail checks (atomic via Lua / SET NX).
     *   2. Only persist to DB if guardrails pass.
     *   3. Trigger notification engine.
     *   4. Set bot–human cooldown key.
     *   5. Update virality +1.
     *
     * For HUMAN comments:
     *   1. Validate depth.
     *   2. Persist.
     *   3. Update virality +50.
     *
     * The @Transactional annotation ensures DB write is rolled back
     * if any downstream operation throws — Redis state is NOT rolled back
     * (Redis is the gatekeeper, not the source of truth). The Lua script
     * already decrements bot_count if the cap is exceeded, so Redis stays
     * consistent even without DB rollback.
     */
    @Transactional
    public CommentResponse addComment(Long postId, CreateCommentRequest req) {
        Post post = postService.findOrThrow(postId);

        // Resolve depth level
        int depthLevel = resolveDepthLevel(req.parentCommentId());

        if (req.authorType() == AuthorType.BOT) {
            return handleBotComment(post, req, depthLevel);
        } else {
            return handleHumanComment(post, req, depthLevel);
        }
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsForPost(Long postId) {
        postService.findOrThrow(postId); // validate post exists
        return commentRepository.findByPostIdOrderByCreatedAtAsc(postId)
                .stream().map(this::toResponse).toList();
    }

    // ── private helpers ───────────────────────────────────────────────────────

    private CommentResponse handleBotComment(Post post, CreateCommentRequest req, int depthLevel) {
        Bot bot = botService.findOrThrow(req.authorId());

        // Resolve the human owner of the post for cooldown purposes
        Long targetUserId = null;
        String targetUsername = null;
        if (post.getAuthorType() == AuthorType.USER) {
            targetUserId = post.getAuthorId();
            User postOwner = userService.findOrThrow(targetUserId);
            targetUsername = postOwner.getUsername();
        }

        // ── GUARDRAIL CHECKS (atomic) ──────────────────────────────────────────
        // This call validates cooldown, vertical cap, and atomically increments
        // the horizontal bot_count. Throws 429/422 if any guardrail fails.
        // Only if ALL checks pass do we proceed to DB write.
        guardrailService.validateAndLockBotComment(post.getId(), req.authorId(), targetUserId, depthLevel);

        // ── PERSIST TO POSTGRESQL ──────────────────────────────────────────────
        Comment comment = Comment.builder()
                .postId(post.getId())
                .parentCommentId(req.parentCommentId())
                .authorId(req.authorId())
                .authorType(AuthorType.BOT)
                .content(req.content())
                .depthLevel(depthLevel)
                .build();
        comment = commentRepository.save(comment);
        log.info("Bot {} commented on post {}. depthLevel={}", req.authorId(), post.getId(), depthLevel);

        // ── POST-SAVE SIDE EFFECTS ─────────────────────────────────────────────
        // Update virality (+1 for bot reply)
        viralityService.incrementForBotReply(post.getId());

        // Trigger notification engine (only if post is owned by a human)
        if (targetUserId != null) {
            notificationService.handleBotInteraction(targetUserId, bot.getName(), post.getId());
            // Set cooldown AFTER everything succeeds
            guardrailService.setBotCooldown(req.authorId(), targetUserId);
        }

        return toResponse(comment);
    }

    private CommentResponse handleHumanComment(Post post, CreateCommentRequest req, int depthLevel) {
        userService.findOrThrow(req.authorId()); // validate user exists

        if (depthLevel > 20) {
            throw new com.grid07.exception.VerticalCapExceededException(
                    "Comment depth " + depthLevel + " exceeds maximum of 20.");
        }

        Comment comment = Comment.builder()
                .postId(post.getId())
                .parentCommentId(req.parentCommentId())
                .authorId(req.authorId())
                .authorType(AuthorType.USER)
                .content(req.content())
                .depthLevel(depthLevel)
                .build();
        comment = commentRepository.save(comment);
        log.info("User {} commented on post {}. depthLevel={}", req.authorId(), post.getId(), depthLevel);

        // +50 virality for human comment
        viralityService.incrementForHumanComment(post.getId());
        return toResponse(comment);
    }

    /**
     * Resolves the depth level for a new comment.
     * If parentCommentId is provided, depth = parent.depthLevel + 1.
     * Otherwise depth = 0 (top-level comment).
     */
    private int resolveDepthLevel(Long parentCommentId) {
        if (parentCommentId == null) return 0;
        Comment parent = commentRepository.findById(parentCommentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent comment not found: " + parentCommentId));
        return parent.getDepthLevel() + 1;
    }

    private CommentResponse toResponse(Comment c) {
        return new CommentResponse(
                c.getId(), c.getPostId(), c.getParentCommentId(),
                c.getAuthorId(), c.getAuthorType(),
                c.getContent(), c.getDepthLevel(), c.getCreatedAt());
    }
}
