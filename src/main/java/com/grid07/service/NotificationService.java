package com.grid07.service;

import com.grid07.redis.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;

/**
 * Notification engine with smart batching.
 *
 * Flow when bot interacts with a user's post:
 *   1. Check if user:{id} notification cooldown key exists in Redis.
 *   2a. If YES  → push notification string into user:{id}:pending_notifs list.
 *   2b. If NO   → log "Push Notification Sent" + set 15-min cooldown key.
 *
 * The scheduled sweeper (NotificationSweeper) drains pending_notifs every 5 min.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final RedisTemplate<String, String> redisTemplate;

    @Value("${app.redis.notification-cooldown-ttl-minutes:15}")
    private int notifCooldownTtlMinutes;

    /**
     * Handle a bot interaction notification for a user.
     *
     * @param userId  the human user who owns the post
     * @param botName name of the bot that interacted
     * @param postId  the post ID for context
     */
    public void handleBotInteraction(Long userId, String botName, Long postId) {
        String cooldownKey = RedisKeys.notificationCooldown(userId);
        String pendingKey  = RedisKeys.pendingNotifications(userId);
        String message     = botName + " replied to your post #" + postId;

        Boolean cooldownExists = redisTemplate.hasKey(cooldownKey);

        if (Boolean.TRUE.equals(cooldownExists)) {
            // User was recently notified — batch this notification
            redisTemplate.opsForList().rightPush(pendingKey, message);
            log.debug("Notification queued for user {}: '{}'", userId, message);
        } else {
            // No recent notification — send immediately and start cooldown
            log.info("Push Notification Sent to User {}: '{}'", userId, message);
            // SET with NX + EX: atomic, only first concurrent call wins
            redisTemplate.opsForValue()
                    .setIfAbsent(cooldownKey, botName, Duration.ofMinutes(notifCooldownTtlMinutes));
        }
    }
}
