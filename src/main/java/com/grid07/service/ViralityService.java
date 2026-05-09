package com.grid07.service;

import com.grid07.redis.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Manages the real-time virality score for posts in Redis.
 *
 * Scores:
 *   Bot Reply    = +1
 *   Human Like   = +20
 *   Human Comment= +50
 *
 * Using INCRBY means every increment is a single atomic operation —
 * no read-modify-write race possible.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ViralityService {

    private static final long BOT_REPLY_SCORE     = 1L;
    private static final long HUMAN_LIKE_SCORE    = 20L;
    private static final long HUMAN_COMMENT_SCORE = 50L;

    private final RedisTemplate<String, String> redisTemplate;

    /** Called when a bot adds a comment to the post. */
    public void incrementForBotReply(Long postId) {
        Long score = redisTemplate.opsForValue()
                .increment(RedisKeys.viralityScore(postId), BOT_REPLY_SCORE);
        log.debug("Post {} virality after bot reply: {}", postId, score);
    }

    /** Called when a human user likes the post. */
    public void incrementForHumanLike(Long postId) {
        Long score = redisTemplate.opsForValue()
                .increment(RedisKeys.viralityScore(postId), HUMAN_LIKE_SCORE);
        log.debug("Post {} virality after human like: {}", postId, score);
    }

    /** Called when a human user comments on the post. */
    public void incrementForHumanComment(Long postId) {
        Long score = redisTemplate.opsForValue()
                .increment(RedisKeys.viralityScore(postId), HUMAN_COMMENT_SCORE);
        log.debug("Post {} virality after human comment: {}", postId, score);
    }

    /** Returns current virality score (0 if never set). */
    public long getViralityScore(Long postId) {
        String val = redisTemplate.opsForValue().get(RedisKeys.viralityScore(postId));
        return val == null ? 0L : Long.parseLong(val);
    }
}
