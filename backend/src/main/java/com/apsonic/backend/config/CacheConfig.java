package com.apsonic.backend.config;

import com.apsonic.backend.modules.category.dto.CategoryResponse;
import com.apsonic.backend.modules.cms.dto.CmsConfigResponse;
import com.apsonic.backend.modules.page.dto.PageDtos.PublicPage;
import com.apsonic.backend.modules.servicefaq.dto.ServiceFaqResponse;
import com.apsonic.backend.modules.servicefeaturecard.dto.ServiceFeatureCardResponse;
import com.apsonic.backend.modules.servicelocation.dto.ServiceLocationResponse;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * Redis-backed caching.
 *
 * <ul>
 *   <li>Values are stored as JSON with a fixed target type per cache. The previous default (JDK serialization) failed
 *       with a 500 for every request because the cached DTO was not {@code Serializable}, and open-ended polymorphic
 *       deserialization is avoided on purpose.</li>
 *   <li>Entries expire, so a missed eviction can never leave stale content forever.</li>
 *   <li>A cache failure is logged loudly but never fails the request: public pages must still be served from the
 *       database when Redis misbehaves.</li>
 * </ul>
 * Every new {@code @Cacheable} cache must be registered below with its own typed serializer.
 */
@Slf4j
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    public static final String CMS_CONFIGS = "cmsConfigs";
    static final Duration CMS_CONFIGS_TTL = Duration.ofHours(1);

    /**
     * Role + permission names of a user, keyed by user id. {@code User.roles} and {@code Role.permissions} are
     * lazy associations; without this cache, every authenticated request (every bearer-token-carrying call)
     * re-walks that join chain from scratch in {@code CustomUserDetailsService}. A short TTL keeps a role change
     * from an admin visible within minutes without needing an explicit eviction path for every edge case, while
     * {@code UserServiceImpl.updateUser} still evicts immediately when it reassigns roles.
     */
    public static final String USER_AUTHORITIES = "userAuthorities";
    static final Duration USER_AUTHORITIES_TTL = Duration.ofMinutes(5);

    /**
     * The public, already-sanitized copy of a published CMS page, keyed by slug. Without this, {@code
     * PageQueryService.published} runs the OWASP sanitizer over the whole page tree on every single visit to
     * every CMS page, even though the content only changes when an editor publishes. {@code PageCommandService}
     * evicts the affected slug(s) on publish/unpublish/archive/rename; the short TTL is a safety net for any path
     * that doesn't.
     */
    public static final String PUBLIC_PAGES = "publicPages";
    static final Duration PUBLIC_PAGES_TTL = Duration.ofMinutes(5);

    /**
     * The public category list, keyed by brand+locale. Hit on nearly every storefront page load (product
     * filters), previously a plain database read every time. {@code CategoryServiceImpl} evicts the whole cache
     * on any admin write, since the brand/locale key combinations aren't worth tracking individually.
     */
    public static final String PUBLIC_CATEGORIES = "publicCategories";
    static final Duration PUBLIC_CATEGORIES_TTL = Duration.ofMinutes(10);

    /**
     * The public location list (offices, dealers, service points) that feeds the homepage finder and the
     * services page's branch offices block. {@code ServiceLocationServiceImpl} evicts the whole cache on any
     * admin save, delete or reset.
     */
    public static final String PUBLIC_SERVICE_LOCATIONS = "publicServiceLocations";
    static final Duration PUBLIC_SERVICE_LOCATIONS_TTL = Duration.ofMinutes(10);

    /** The Service page's FAQ list. {@code ServiceFaqServiceImpl} evicts the whole cache on any admin write. */
    public static final String PUBLIC_SERVICE_FAQS = "publicServiceFaqs";
    static final Duration PUBLIC_SERVICE_FAQS_TTL = Duration.ofMinutes(10);

    /** The Service page's feature-card list. {@code ServiceFeatureCardServiceImpl} evicts the whole cache on any admin write. */
    public static final String PUBLIC_SERVICE_FEATURE_CARDS = "publicServiceFeatureCards";
    static final Duration PUBLIC_SERVICE_FEATURE_CARDS_TTL = Duration.ofMinutes(10);

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory, ObjectMapper objectMapper) {
        RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
                .disableCachingNullValues()
                .entryTtl(Duration.ofMinutes(10))
                .prefixCacheNameWith("apsonic:");

        RedisCacheConfiguration cmsConfigs = defaults
                .entryTtl(CMS_CONFIGS_TTL)
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<>(objectMapper, CmsConfigResponse.class)));

        RedisCacheConfiguration userAuthorities = defaults
                .entryTtl(USER_AUTHORITIES_TTL)
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<>(objectMapper, Set.class)));

        RedisCacheConfiguration publicPages = defaults
                .entryTtl(PUBLIC_PAGES_TTL)
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<>(objectMapper, PublicPage.class)));

        JavaType categoryListType = objectMapper.getTypeFactory().constructCollectionType(List.class, CategoryResponse.class);
        RedisCacheConfiguration publicCategories = defaults
                .entryTtl(PUBLIC_CATEGORIES_TTL)
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<List<CategoryResponse>>(objectMapper, categoryListType)));

        JavaType serviceLocationListType = objectMapper.getTypeFactory().constructCollectionType(List.class, ServiceLocationResponse.class);
        RedisCacheConfiguration publicServiceLocations = defaults
                .entryTtl(PUBLIC_SERVICE_LOCATIONS_TTL)
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<List<ServiceLocationResponse>>(objectMapper, serviceLocationListType)));

        JavaType serviceFaqListType = objectMapper.getTypeFactory().constructCollectionType(List.class, ServiceFaqResponse.class);
        RedisCacheConfiguration publicServiceFaqs = defaults
                .entryTtl(PUBLIC_SERVICE_FAQS_TTL)
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<List<ServiceFaqResponse>>(objectMapper, serviceFaqListType)));

        JavaType serviceFeatureCardListType = objectMapper.getTypeFactory().constructCollectionType(List.class, ServiceFeatureCardResponse.class);
        RedisCacheConfiguration publicServiceFeatureCards = defaults
                .entryTtl(PUBLIC_SERVICE_FEATURE_CARDS_TTL)
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<List<ServiceFeatureCardResponse>>(objectMapper, serviceFeatureCardListType)));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaults)
                .withCacheConfiguration(CMS_CONFIGS, cmsConfigs)
                .withCacheConfiguration(USER_AUTHORITIES, userAuthorities)
                .withCacheConfiguration(PUBLIC_PAGES, publicPages)
                .withCacheConfiguration(PUBLIC_CATEGORIES, publicCategories)
                .withCacheConfiguration(PUBLIC_SERVICE_LOCATIONS, publicServiceLocations)
                .withCacheConfiguration(PUBLIC_SERVICE_FAQS, publicServiceFaqs)
                .withCacheConfiguration(PUBLIC_SERVICE_FEATURE_CARDS, publicServiceFeatureCards)
                .build();
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler();
    }

    /** Logs and swallows cache errors so the underlying method (the database read) still runs. */
    static class LoggingCacheErrorHandler implements CacheErrorHandler {
        @Override
        public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
            log.error("Cache read failed (cache={}, key={}); serving from the source instead", cache.getName(), key, e);
        }

        @Override
        public void handleCachePutError(RuntimeException e, Cache cache, Object key, Object value) {
            log.error("Cache write failed (cache={}, key={}); continuing without caching", cache.getName(), key, e);
        }

        @Override
        public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
            // A failed eviction could leave stale content until the entry expires: say so clearly.
            log.error("Cache eviction FAILED (cache={}, key={}); stale data may be served until it expires", cache.getName(), key, e);
        }

        @Override
        public void handleCacheClearError(RuntimeException e, Cache cache) {
            log.error("Cache clear failed (cache={})", cache.getName(), e);
        }
    }
}
