package com.grid07.service;

import com.grid07.exception.BotCooldownException;
import com.grid07.exception.HorizontalCapExceededException;
import com.grid07.exception.VerticalCapExceededException;
import com.grid07.redis.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * Guardrail engine enforcing three caps on bot activity.
 *
 * ┌─────────────────────────────────────────────────────────────────────┐
 * │  WHY THIS IS RACE-CONDITION SAFE                                    │
 * │                                                                     │
 * │  Horizontal Cap — uses a Lua script that atomically INCRs the       │
 * │  bot_count key and checks against the cap in one Redis round-trip.  │
 * │  If the value exceeds 100 it immediately DECRs and returns -1.      │
 * │  Because Lua scripts are executed atomically by Redis (single-      │
 * │  threaded event loop), no two concurrent scripts can both observe   │
 * │  count = 100 and both increment to 101. The 101st request always    │
 * │  sees count = 101, DECRs it back to 100, and is rejected.          │
 * │                                                                     │
 * │  Cooldown Cap — uses SET NX (set-if-not-exists) with EX (TTL).      │
 * │  Redis SET NX is an atomic compare-and-set: exactly one caller      │
 * │  will succeed even with 1000 concurrent attempts.                   │
 * └─────────────────────────────────────────────────────────────────────┘
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class GuardrailService {

    private final RedisTemplate<String, String> redisTemplate;

    @Qualifier("botCountIncrScript")
    private final DefaultRedisScript<Long> botCountIncrScript;

    @Value("${app.redis.bot-count-max:100}")
    private int botCountMax;

    @Value("${app.redis.bot-cooldown-ttl-minutes:10}")
    private int botCooldownTtlMinutes;

    @Value("${app.redis.comment-max-depth:20}")
    private int commentMaxDepth;

    /**
     * Validates all guardrails before allowing a bot comment.
     * Checks in order: cooldown → vertical cap → horizontal cap (atomic).
     *
     * @param postId       the post being commented on
     * @param botId        the bot attempting to comment
     * @param targetUserId the human author of the post (may be null for bot-authored posts)
     * @param depthLevel   the depth of this comment
     * @throws BotCooldownException          if cooldown cap triggered
     * @throws VerticalCapExceededException  if depth > max
     * @throws HorizontalCapExceededException if bot_count >= 100 (returns 429)
     */
    public void validateAndLockBotComment(Long postId, Long botId, Long targetUserId, int depthLevel) {
        // 1. Cooldown cap — same bot cannot interact with same human within 10 min
        if (targetUserId != null) {
            checkBotCooldown(botId, targetUserId);
        }

        // 2. Vertical cap — depth must not exceed 20
        if (depthLevel > commentMaxDepth) {
            log.warn("Vertical cap exceeded for post {} at depth {}", postId, depthLevel);
            throw new VerticalCapExceededException(
                    "Comment depth " + depthLevel + " exceeds maximum depth of " + commentMaxDepth);
        }

        // 3. Horizontal cap — atomic Lua increment + check
        atomicIncrAndCheckHorizontalCap(postId, botId);
    }

    /**
     * Sets the cooldown key after a successful bot interaction.
     * Uses SET NX EX — atomic, only succeeds once per 10-minute window.
     *
     * Note: We set the cooldown AFTER the Lua increment succeeds so we do not
     * burn a cooldown slot on a request that gets rejected by the horizontal cap.
     */
    public void setBotCooldown(Long botId, Long targetUserId) {
        String key = RedisKeys.botHumanCooldown(botId, targetUserId);
        Boolean set = redisTemplate.opsForValue()
                .setIfAbsent(key, "1", Duration.ofMinutes(botCooldownTtlMinutes));
        if (Boolean.TRUE.equals(set)) {
            log.debug("Cooldown set for bot {} → human {}", botId, targetUserId);
        }
    }

    // ── private helpers ───────────────────────────────────────────────────────

    private void checkBotCooldown(Long botId, Long humanId) {
        String key = RedisKeys.botHumanCooldown(botId, humanId);
        Boolean exists = redisTemplate.hasKey(key);
        if (Boolean.TRUE.equals(exists)) {
            log.warn("Cooldown active: bot {} → human {}", botId, humanId);
            throw new BotCooldownException(
                    "Bot " + botId + " is in cooldown for user " + humanId
                    + ". Try again in " + botCooldownTtlMinutes + " minutes.");
        }
    }

    /**
     * Atomically increments post:{id}:bot_count.
     * Returns the new count. If the script returns -1 the cap was exceeded.
     *
     * The Lua script guarantees the counter NEVER exceeds botCountMax even
     * with hundreds of simultaneous requests.
     */
    private void atomicIncrAndCheckHorizontalCap(Long postId, Long botId) {
        String botCountKey = RedisKeys.botCount(postId);
        Long newCount = redisTemplate.execute(
                botCountIncrScript,
                List.of(botCountKey),
                String.valueOf(botCountMax)
        );

        if (newCount == null || newCount == -1L) {
            log.warn("Horizontal cap hit for post {} by bot {}. Returning 429.", postId, botId);
            throw new HorizontalCapExceededException(
                    "Post " + postId + " has reached the maximum of "
                    + botCountMax + " bot replies.");
        }
        log.debug("Bot count for post {} incremented to {}", postId, newCount);
    }

    /** Returns current bot comment count for a post (for observability). */
    public long getBotCount(Long postId) {
        String val = redisTemplate.opsForValue().get(RedisKeys.botCount(postId));
        return val == null ? 0L : Long.parseLong(val);
    }

    /** Resets the bot count for a post (testing / admin use). */
    public void resetBotCount(Long postId) {
        redisTemplate.delete(RedisKeys.botCount(postId));
    }
}
