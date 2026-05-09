package com.grid07.concurrency;

import com.grid07.dto.request.CreateBotRequest;
import com.grid07.dto.request.CreateCommentRequest;
import com.grid07.dto.request.CreatePostRequest;
import com.grid07.dto.request.CreateUserRequest;
import com.grid07.entity.AuthorType;
import com.grid07.repository.CommentRepository;
import com.grid07.service.BotService;
import com.grid07.service.CommentService;
import com.grid07.service.PostService;
import com.grid07.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CRITICAL CONCURRENCY TEST
 *
 * Simulates 200 concurrent bot comment requests on the same post.
 * Asserts that EXACTLY 100 comments are stored in PostgreSQL.
 *
 * This test proves the Lua script atomic increment is race-condition-free.
 */
@SpringBootTest
@ActiveProfiles("test")
class ConcurrencyTest {

    @Autowired private CommentService    commentService;
    @Autowired private PostService       postService;
    @Autowired private UserService       userService;
    @Autowired private BotService        botService;
    @Autowired private CommentRepository commentRepository;

    private Long postId;
    private Long botId;

    @BeforeEach
    void setUp() {
        // Create a human user as the post author
        var user = userService.createUser(new CreateUserRequest("concurrentUser_" + System.nanoTime(), false));
        var bot  = botService.createBot(new CreateBotRequest("SpamBot_" + System.nanoTime(), "Test bot"));
        botId = bot.id();

        var post = postService.createPost(new CreatePostRequest(user.id(), AuthorType.USER, "Concurrent test post"));
        postId = post.id();
    }

    @Test
    void given200ConcurrentBotComments_exactlyHundredShouldBeStored() throws InterruptedException {
        int threadCount = 200;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch  = new CountDownLatch(1); // hold all threads until signal
        CountDownLatch doneLatch   = new CountDownLatch(threadCount);

        AtomicInteger accepted  = new AtomicInteger(0);
        AtomicInteger rejected  = new AtomicInteger(0);

        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            final int idx = i;
            futures.add(executor.submit(() -> {
                try {
                    startLatch.await(); // wait for the starting gun
                    var req = new CreateCommentRequest(
                            botId, AuthorType.BOT,
                            "Concurrent bot comment #" + idx,
                            null, null);
                    commentService.addComment(postId, req);
                    accepted.incrementAndGet();
                } catch (Exception ex) {
                    rejected.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            }));
        }

        startLatch.countDown(); // fire all 200 threads simultaneously
        doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // ── ASSERTIONS ────────────────────────────────────────────────────────
        long dbBotComments = commentRepository.countByPostIdAndAuthorType(postId, AuthorType.BOT);

        System.out.println("=== Concurrency Test Results ===");
        System.out.println("Accepted : " + accepted.get());
        System.out.println("Rejected : " + rejected.get());
        System.out.println("DB count : " + dbBotComments);

        // DB must store EXACTLY 100 — no more, no less
        assertThat(dbBotComments)
                .as("Database must store EXACTLY 100 bot comments despite 200 concurrent requests")
                .isEqualTo(100L);

        assertThat(accepted.get())
                .as("Exactly 100 requests should be accepted")
                .isEqualTo(100);

        assertThat(rejected.get())
                .as("Exactly 100 requests should be rejected (429)")
                .isEqualTo(100);
    }
}
