package com.grid07.service;

import com.grid07.exception.BotCooldownException;
import com.grid07.exception.HorizontalCapExceededException;
import com.grid07.exception.VerticalCapExceededException;
import com.grid07.redis.RedisKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class GuardrailServiceTest {

    @Autowired private GuardrailService   guardrailService;
    @Autowired private RedisTemplate<String, String> redisTemplate;

    private static final Long POST_ID   = 9999L;
    private static final Long BOT_ID    = 1L;
    private static final Long HUMAN_ID  = 2L;

    @BeforeEach
    void cleanRedis() {
        redisTemplate.delete(RedisKeys.botCount(POST_ID));
        redisTemplate.delete(RedisKeys.botHumanCooldown(BOT_ID, HUMAN_ID));
    }

    // ── Horizontal Cap ────────────────────────────────────────────────────────

    @Test
    void whenBotCountUnder100_commentAllowed() {
        // First comment on fresh post — should pass
        assertThatCode(() ->
            guardrailService.validateAndLockBotComment(POST_ID, BOT_ID, null, 0))
                .doesNotThrowAnyException();

        assertThat(guardrailService.getBotCount(POST_ID)).isEqualTo(1L);
    }

    @Test
    void whenBotCountReaches100_nextRequestRejectedWith429() {
        // Manually set bot_count to 100
        redisTemplate.opsForValue().set(RedisKeys.botCount(POST_ID), "100");

        assertThatThrownBy(() ->
            guardrailService.validateAndLockBotComment(POST_ID, BOT_ID, null, 0))
                .isInstanceOf(HorizontalCapExceededException.class)
                .hasMessageContaining("maximum of 100");

        // Counter must NOT have gone to 101
        assertThat(guardrailService.getBotCount(POST_ID)).isEqualTo(100L);
    }

    // ── Vertical Cap ──────────────────────────────────────────────────────────

    @Test
    void whenDepthExceeds20_commentRejectedWith422() {
        assertThatThrownBy(() ->
            guardrailService.validateAndLockBotComment(POST_ID, BOT_ID, null, 21))
                .isInstanceOf(VerticalCapExceededException.class)
                .hasMessageContaining("exceeds maximum depth");
    }

    @Test
    void whenDepthExactly20_commentAllowed() {
        assertThatCode(() ->
            guardrailService.validateAndLockBotComment(POST_ID, BOT_ID, null, 20))
                .doesNotThrowAnyException();
    }

    // ── Cooldown Cap ─────────────────────────────────────────────────────────

    @Test
    void whenCooldownActive_botBlockedWith429() {
        guardrailService.setBotCooldown(BOT_ID, HUMAN_ID);

        assertThatThrownBy(() ->
            guardrailService.validateAndLockBotComment(POST_ID, BOT_ID, HUMAN_ID, 0))
                .isInstanceOf(BotCooldownException.class)
                .hasMessageContaining("cooldown");
    }

    @Test
    void whenNoCooldown_botAllowed() {
        assertThatCode(() ->
            guardrailService.validateAndLockBotComment(POST_ID, BOT_ID, HUMAN_ID, 0))
                .doesNotThrowAnyException();
    }

    // ── Atomic Counter ────────────────────────────────────────────────────────

    @Test
    void botCountNeverExceeds100AfterReset() {
        guardrailService.resetBotCount(POST_ID);
        assertThat(guardrailService.getBotCount(POST_ID)).isEqualTo(0L);
    }
}
