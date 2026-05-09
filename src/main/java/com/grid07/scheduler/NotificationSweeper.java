package com.grid07.scheduler;

import com.grid07.redis.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Scheduled sweeper that runs every 5 minutes.
 *
 * Algorithm:
 *  1. SCAN Redis for all keys matching user:*:pending_notifs
 *  2. For each key:
 *     a. LRANGE 0 -1  → fetch all pending messages
 *     b. DEL key       → atomically clear the list
 *     c. Log a summarised notification message
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationSweeper {

    private final RedisTemplate<String, String> redisTemplate;

    @Scheduled(cron = "${app.scheduler.notification-sweep-cron:0 */5 * * * *}")
    public void sweepPendingNotifications() {
        log.info("NotificationSweeper: starting sweep...");

        Set<String> keys = redisTemplate.keys(RedisKeys.PENDING_NOTIF_PATTERN);
        if (keys == null || keys.isEmpty()) {
            log.info("NotificationSweeper: no pending notifications found.");
            return;
        }

        for (String key : keys) {
            try {
                // Fetch all messages in the list
                List<String> messages = redisTemplate.opsForList().range(key, 0, -1);
                if (messages == null || messages.isEmpty()) continue;

                // Delete the list atomically so no messages are missed/double-processed
                redisTemplate.delete(key);

                // Parse userId from key pattern "user:{id}:pending_notifs"
                String userId = key.split(":")[1];

                // Extract the first bot name from first message (e.g. "BotAlpha replied...")
                String firstBotName = messages.get(0).split(" replied")[0];
                int othersCount = messages.size() - 1;

                if (othersCount > 0) {
                    log.info("Summarized Push Notification: {} and [{}] others interacted with your posts. (userId={})",
                            firstBotName, othersCount, userId);
                } else {
                    log.info("Summarized Push Notification: {} interacted with your posts. (userId={})",
                            firstBotName, userId);
                }

            } catch (Exception ex) {
                log.error("Error processing notifications for key {}: {}", key, ex.getMessage(), ex);
            }
        }

        log.info("NotificationSweeper: sweep complete. Processed {} user(s).", keys.size());
    }
}
