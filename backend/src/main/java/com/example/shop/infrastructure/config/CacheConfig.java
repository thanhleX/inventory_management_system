package com.example.shop.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String CACHE_ROLE_PERMISSIONS = "rolePermissions";
    public static final String CACHE_CATEGORIES = "categories";
    public static final String CACHE_ATTRIBUTES = "attributes";
    public static final String CACHE_FEATURED_PRODUCTS = "featuredProducts";

    /**
     * Cấu hình Redis Cache Manager khi biến môi trường spring.cache.type=redis.
     * Sử dụng cho môi trường Production / Docker Cluster.
     */
    @Bean
    @ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis")
    @Primary
    public CacheManager redisCacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofHours(1))
                .disableCachingNullValues()
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(new GenericJackson2JsonRedisSerializer()));

        Map<String, RedisCacheConfiguration> cacheConfigurations = new HashMap<>();
        // TTL riêng cho từng loại cache
        cacheConfigurations.put(CACHE_ROLE_PERMISSIONS, defaultConfig.entryTtl(Duration.ofHours(1)));
        cacheConfigurations.put(CACHE_CATEGORIES, defaultConfig.entryTtl(Duration.ofHours(12)));
        cacheConfigurations.put(CACHE_ATTRIBUTES, defaultConfig.entryTtl(Duration.ofHours(12)));
        cacheConfigurations.put(CACHE_FEATURED_PRODUCTS, defaultConfig.entryTtl(Duration.ofMinutes(30)));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(cacheConfigurations)
                .build();
    }

    /**
     * In-Memory Fallback Cache Manager khi chạy môi trường Local Development (mặc định)
     * giúp ứng dụng chạy độc lập, không bắt buộc phải có Redis Server chạy cục bộ.
     */
    @Bean
    @ConditionalOnProperty(name = "spring.cache.type", havingValue = "simple", matchIfMissing = true)
    public CacheManager simpleCacheManager() {
        return new ConcurrentMapCacheManager(
                CACHE_ROLE_PERMISSIONS,
                CACHE_CATEGORIES,
                CACHE_ATTRIBUTES,
                CACHE_FEATURED_PRODUCTS
        );
    }
}
