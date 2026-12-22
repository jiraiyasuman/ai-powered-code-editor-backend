package com.ai_powered_code_editor.config;

import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

import java.time.Duration;

@Configuration
public class LoginRateLimiterConfig {

    // Reuse the Boot-managed client and its credentials/TLS configuration.
    // This module assumes standalone Redis, not cluster mode.
    @Bean(name = "loginRateLimitConnection", destroyMethod = "close")
    public StatefulRedisConnection<byte[], byte[]> loginRateLimitConnection(
            LettuceConnectionFactory factory) {
        if (!(factory.getNativeClient() instanceof RedisClient client)) {
            throw new IllegalStateException("Standalone Lettuce Redis client required");
        }
        var connection = client.connect(ByteArrayCodec.INSTANCE);
        try {
            if (factory.getDatabase() != 0) {
                connection.sync().select(factory.getDatabase());
            }
            return connection;
        } catch (RuntimeException ex) {
            connection.close();
            throw ex;
        }
    }

    @Bean
    public LettuceBasedProxyManager<byte[]> loginProxyManager(
            @Qualifier("loginRateLimitConnection")
            StatefulRedisConnection<byte[], byte[]> connection) {
        return Bucket4jLettuce.casBasedBuilder(connection)
                .expirationAfterWrite(ExpirationAfterWriteStrategy
                        .basedOnTimeForRefillingBucketUpToMax(Duration.ofMinutes(1)))
                .build();
    }
}
