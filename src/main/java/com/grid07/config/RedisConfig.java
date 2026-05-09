package com.grid07.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.scripting.support.StaticScriptSource;

import java.util.List;

@Configuration
public class RedisConfig {

    /**
     * StringRedisTemplate-like RedisTemplate<String, String> for all our use-cases.
     * Using StringRedisSerializer ensures keys/values are stored as plain text —
     * easy to inspect via redis-cli and no JDK serialization overhead.
     */
    @Bean
    public RedisTemplate<String, String> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        StringRedisSerializer serializer = new StringRedisSerializer();
        template.setKeySerializer(serializer);
        template.setValueSerializer(serializer);
        template.setHashKeySerializer(serializer);
        template.setHashValueSerializer(serializer);

        template.setEnableTransactionSupport(false); // We use Lua for atomicity
        template.afterPropertiesSet();
        return template;
    }

    /**
     * Lua script: atomically increments bot_count for a post and returns the new value.
     *
     * WHY LUA?
     * A plain INCR + GET sequence is NOT atomic. Between the INCR and the subsequent
     * comparison, another thread could also INCR, causing both threads to believe they
     * are within the limit. The Lua script runs as a single indivisible unit on the
     * Redis server — no other command can interleave. This guarantees that exactly 100
     * comments are accepted even under 200+ concurrent requests.
     *
     * Script behaviour:
     *   - KEYS[1] = the bot_count key (e.g. post:42:bot_count)
     *   - ARGV[1] = the cap (100)
     *   - Returns the incremented count if ≤ cap, or -1 if the cap was already reached
     *     (meaning the caller should reject with 429).
     */
    @Bean("botCountIncrScript")
    public DefaultRedisScript<Long> botCountIncrScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptSource(new StaticScriptSource("""
            local current = redis.call('INCR', KEYS[1])
            if current > tonumber(ARGV[1]) then
                redis.call('DECR', KEYS[1])
                return -1
            end
            return current
            """));
        script.setResultType(Long.class);
        return script;
    }
}
