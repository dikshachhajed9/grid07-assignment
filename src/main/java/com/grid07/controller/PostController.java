package com.grid07.controller;

import com.grid07.dto.request.CreateCommentRequest;
import com.grid07.dto.request.CreatePostRequest;
import com.grid07.dto.request.LikePostRequest;
import com.grid07.dto.response.ApiResponse;
import com.grid07.dto.response.CommentResponse;
import com.grid07.dto.response.LikeResponse;
import com.grid07.dto.response.PostResponse;
import com.grid07.service.CommentService;
import com.grid07.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
@Tag(name = "Posts", description = "Post creation, likes, and comment endpoints")
public class PostController {

    private final PostService    postService;
    private final CommentService commentService;

    // ── POST /api/posts ────────────────────────────────────────────────────────

    @Operation(summary = "Create a new post", description = "Creates a post authored by a User or Bot.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Post created"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation error"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Author not found")
    })
    @PostMapping
    public ResponseEntity<ApiResponse<PostResponse>> createPost(@Valid @RequestBody CreatePostRequest req) {
        PostResponse response = postService.createPost(req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Post created successfully.", response));
    }

    // ── GET /api/posts ─────────────────────────────────────────────────────────

    @Operation(summary = "List all posts")
    @GetMapping
    public ResponseEntity<ApiResponse<List<PostResponse>>> getAllPosts() {
        return ResponseEntity.ok(ApiResponse.success(postService.getAllPosts()));
    }

    // ── GET /api/posts/{postId} ────────────────────────────────────────────────

    @Operation(summary = "Get a single post by ID")
    @GetMapping("/{postId}")
    public ResponseEntity<ApiResponse<PostResponse>> getPost(
            @Parameter(description = "Post ID") @PathVariable Long postId) {
        return ResponseEntity.ok(ApiResponse.success(postService.getPost(postId)));
    }

    // ── POST /api/posts/{postId}/comments ─────────────────────────────────────

    @Operation(
        summary = "Add a comment to a post",
        description = "Enforces guardrails: horizontal cap (100 bot replies), vertical cap (depth ≤ 20), bot cooldown (10 min)."
    )
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Comment created"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Post or author not found"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Vertical cap exceeded (depth > 20)"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Horizontal cap exceeded OR bot cooldown active")
    })
    @PostMapping("/{postId}/comments")
    public ResponseEntity<ApiResponse<CommentResponse>> addComment(
            @Parameter(description = "Post ID") @PathVariable Long postId,
            @Valid @RequestBody CreateCommentRequest req) {
        CommentResponse response = commentService.addComment(postId, req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Comment added successfully.", response));
    }

    // ── GET /api/posts/{postId}/comments ──────────────────────────────────────

    @Operation(summary = "List all comments for a post")
    @GetMapping("/{postId}/comments")
    public ResponseEntity<ApiResponse<List<CommentResponse>>> getComments(
            @PathVariable Long postId) {
        return ResponseEntity.ok(ApiResponse.success(commentService.getCommentsForPost(postId)));
    }

    // ── POST /api/posts/{postId}/like ──────────────────────────────────────────

    @Operation(
        summary = "Like a post",
        description = "Only human users can like. Increments virality score by +20."
    )
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Post liked"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Post or user not found"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Already liked")
    })
    @PostMapping("/{postId}/like")
    public ResponseEntity<ApiResponse<LikeResponse>> likePost(
            @Parameter(description = "Post ID") @PathVariable Long postId,
            @Valid @RequestBody LikePostRequest req) {
        LikeResponse response = postService.likePost(postId, req);
        return ResponseEntity.ok(ApiResponse.success("Post liked.", response));
    }
}
