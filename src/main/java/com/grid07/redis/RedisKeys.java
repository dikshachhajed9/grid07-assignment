package com.grid07.redis;

/**
 * Centralised Redis key definitions.
 * All keys follow the pattern: namespace:identifier:purpose
 * This avoids typos and makes key-space management easy.
 */
public final class RedisKeys {

    private RedisKeys() {}

    /** Real-time virality score for a post. Value = long integer. */
    public static String viralityScore(Long postId) {
        return "post:" + postId + ":virality_score";
    }

    /** Atomic counter of bot comments on a post. Value = long integer. */
    public static String botCount(Long postId) {
        return "post:" + postId + ":bot_count";
    }

    /**
     * Cooldown flag preventing same bot from interacting with same human
     * more than once in 10 minutes. Value = "1". TTL = 10 min.
     */
    public static String botHumanCooldown(Long botId, Long humanId) {
        return "cooldown:bot_" + botId + ":human_" + humanId;
    }

    /**
     * Cooldown flag preventing notification spam to a user.
     * If this key exists, the user was notified within the last 15 minutes.
     * Value = bot name string. TTL = 15 min.
     */
    public static String notificationCooldown(Long userId) {
        return "notif_cooldown:user_" + userId;
    }

    /**
     * Redis List holding batched notification messages for a user.
     * Used when the notification cooldown key exists.
     */
    public static String pendingNotifications(Long userId) {
        return "user:" + userId + ":pending_notifs";
    }

    /**
     * Scan pattern to find all pending notification list keys.
     * Used by the scheduled sweeper.
     */
    public static final String PENDING_NOTIF_PATTERN = "user:*:pending_notifs";
}
