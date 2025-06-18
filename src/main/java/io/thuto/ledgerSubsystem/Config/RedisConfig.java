package io.thuto.ledgerSubsystem.Config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration; // Usually in a @Configuration class
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer; // Simpler and safer default
import org.springframework.data.redis.serializer.StringRedisSerializer;

// This would typically be inside your main @SpringBootApplication class or a dedicated @Configuration class
@Configuration
public class RedisConfig { // Renamed to RedisConfig for clarity

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // Use StringRedisSerializer for keys for human-readability in Redis CLI
        template.setKeySerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer()); // For hash keys (fields within a hash)

        template.setValueSerializer(new GenericJackson2JsonRedisSerializer()); // For values stored directly
        template.setHashValueSerializer(new GenericJackson2JsonRedisSerializer()); // For hash values (field values within a hash)

        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        // Important: DO NOT use objectMapper.enableDefaultTyping() unless you have strict type whitelisting.

        // Register module for Java 8 Date/Time API support
        objectMapper.registerModule(new JavaTimeModule());
        // Configure to serialize Instant/Date as ISO-8601 strings, not timestamps
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // Add any other specific configurations for your ObjectMapper here
        return objectMapper;
    }
}