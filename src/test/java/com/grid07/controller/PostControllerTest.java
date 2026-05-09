package com.grid07.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grid07.dto.request.CreatePostRequest;
import com.grid07.dto.request.LikePostRequest;
import com.grid07.dto.response.PostResponse;
import com.grid07.dto.response.ApiResponse;
import com.grid07.entity.AuthorType;
import com.grid07.service.PostService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PostController.class)
@ActiveProfiles("test")
class PostControllerTest {

    @Autowired MockMvc       mockMvc;
    @Autowired ObjectMapper  objectMapper;

    @MockBean PostService    postService;
    @MockBean com.grid07.service.CommentService commentService;

    @Test
    void createPost_validRequest_returns201() throws Exception {
        var req = new CreatePostRequest(1L, AuthorType.USER, "Hello world!");
        var resp = new PostResponse(1L, 1L, AuthorType.USER, "Hello world!", LocalDateTime.now(), 0L, 0L, 0L);

        when(postService.createPost(any())).thenReturn(resp);

        mockMvc.perform(post("/api/posts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    void createPost_missingContent_returns400() throws Exception {
        var req = new CreatePostRequest(1L, AuthorType.USER, "");

        mockMvc.perform(post("/api/posts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void createPost_missingAuthorId_returns400() throws Exception {
        String json = """
            {"authorType":"USER","content":"Hello"}
            """;
        mockMvc.perform(post("/api/posts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void likePost_validRequest_returns200() throws Exception {
        var req = new LikePostRequest(1L);
        var resp = new com.grid07.dto.response.LikeResponse(1L, 1L, 1L, LocalDateTime.now(), 1L);

        when(postService.likePost(any(Long.class), any())).thenReturn(resp);

        mockMvc.perform(post("/api/posts/1/like")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalLikes").value(1));
    }
}
