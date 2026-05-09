package com.grid07.service;

import com.grid07.redis.RedisKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ViralityServiceTest {

    @Autowired private ViralityService viralityService;
    @Autowired private RedisTemplate<String, String> redisTemplate;

    private static final Long POST_ID = 8888L;

    @BeforeEach
    void cleanUp() {
        redisTemplate.delete(RedisKeys.viralityScore(POST_ID));
    }

    @Test
    void botReply_increments_by1() {
        viralityService.incrementForBotReply(POST_ID);
        assertThat(viralityService.getViralityScore(POST_ID)).isEqualTo(1L);
    }

    @Test
    void humanLike_increments_by20() {
        viralityService.incrementForHumanLike(POST_ID);
        assertThat(viralityService.getViralityScore(POST_ID)).isEqualTo(20L);
    }

    @Test
    void humanComment_increments_by50() {
        viralityService.incrementForHumanComment(POST_ID);
        assertThat(viralityService.getViralityScore(POST_ID)).isEqualTo(50L);
    }

    @Test
    void combinedInteractions_scoreAccumulates() {
        viralityService.incrementForBotReply(POST_ID);      // +1
        viralityService.incrementForHumanLike(POST_ID);     // +20
        viralityService.incrementForHumanComment(POST_ID);  // +50
        assertThat(viralityService.getViralityScore(POST_ID)).isEqualTo(71L);
    }

    @Test
    void noInteractions_scoreIsZero() {
        assertThat(viralityService.getViralityScore(POST_ID)).isEqualTo(0L);
    }
}
