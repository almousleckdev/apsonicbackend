package com.apsonic.backend.modules.trash.service.impl;

import com.apsonic.backend.config.CacheConfig;
import com.apsonic.backend.modules.navigation.service.NavigationService;
import com.apsonic.backend.modules.trash.dto.TrashItemResponse;
import com.apsonic.backend.modules.trash.service.TrashService;
import com.apsonic.backend.shared.exception.BadRequestException;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class TrashServiceImpl implements TrashService {

    private final JdbcTemplate jdbcTemplate;
    private final CacheManager cacheManager;

    private static final String NAVIGATION = "navigation";
    private static final String LOCATIONS = "locations";
    private static final String SERVICES = "services";
    private static final String FAQ_PREFIX = "faq:";
    private static final String CARD_PREFIX = "card:";

    private final NavigationService navigationService;

    public TrashServiceImpl(JdbcTemplate jdbcTemplate, NavigationService navigationService, CacheManager cacheManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.navigationService = navigationService;
        this.cacheManager = cacheManager;
    }

    /**
     * Restore/permanent-delete/clear go around the owning service's own {@code @CacheEvict} (raw JDBC,
     * not a repository save), so a resource with a public cache must be evicted here too, or its public
     * page keeps serving the pre-restore list until the cache's own TTL expires.
     */
    private void evictPublicCache(String resourceType) {
        String cacheName = switch (resourceType.toLowerCase()) {
            case LOCATIONS -> CacheConfig.PUBLIC_SERVICE_LOCATIONS;
            case "categories" -> CacheConfig.PUBLIC_CATEGORIES;
            case "pages", "cms_pages" -> CacheConfig.PUBLIC_PAGES;
            default -> null;
        };
        if (cacheName != null) {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) cache.clear();
        }
    }

    private void evictServicesCaches() {
        for (String cacheName : List.of(CacheConfig.PUBLIC_SERVICE_FAQS, CacheConfig.PUBLIC_SERVICE_FEATURE_CARDS)) {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) cache.clear();
        }
    }

    private String getTableName(String resourceType) {
        return switch (resourceType.toLowerCase()) {
            case "products" -> "products";
            case "categories" -> "categories";
            case "news" -> "news";
            case "users" -> "users";
            case "notifications", "contact" -> "contact_messages";
            case "pages", "cms_pages" -> "cms_pages";
            case LOCATIONS -> "service_locations";
            default -> throw new BadRequestException("Invalid resource type for trash");
        };
    }

    private String getTitleColumn(String resourceType) {
        return switch (resourceType.toLowerCase()) {
            case "products" -> "model_name";
            case "categories" -> "name_en";
            case "news" -> "title_en";
            case "users" -> "email";
            case "notifications", "contact" -> "subject";
            case "pages", "cms_pages" -> "title";
            case LOCATIONS -> "name";
            default -> "id";
        };
    }

    /**
     * FAQs and feature cards share one "Service page" Trash tab even though they live in two separate
     * tables, so their ids are prefixed ({@code faq:} / {@code card:}) to say which table a given id
     * belongs to — their own auto-increment ids are not unique across both tables.
     */
    private List<TrashItemResponse> getServiceTrashItems() {
        List<TrashItemResponse> items = new ArrayList<>();
        items.addAll(jdbcTemplate.query(
                "SELECT id, question_en, deleted_at, deleted_by FROM service_faqs WHERE deleted = true",
                (rs, rowNum) -> TrashItemResponse.builder()
                        .id(FAQ_PREFIX + rs.getLong("id"))
                        .title("FAQ: " + rs.getString("question_en"))
                        .deletedAt(toInstant(rs.getTimestamp("deleted_at")))
                        .deletedBy(rs.getString("deleted_by"))
                        .build()));
        items.addAll(jdbcTemplate.query(
                "SELECT fc.id, fc.category_id, c.name_en AS category_name, fc.deleted_at, fc.deleted_by "
                        + "FROM service_feature_cards fc LEFT JOIN categories c ON c.id = fc.category_id "
                        + "WHERE fc.deleted = true",
                (rs, rowNum) -> {
                    String categoryName = rs.getString("category_name");
                    String label = categoryName != null ? categoryName : "category #" + rs.getLong("category_id");
                    return TrashItemResponse.builder()
                            .id(CARD_PREFIX + rs.getLong("id"))
                            .title("Feature card: " + label)
                            .deletedAt(toInstant(rs.getTimestamp("deleted_at")))
                            .deletedBy(rs.getString("deleted_by"))
                            .build();
                }));
        items.sort(Comparator.comparing(TrashItemResponse::getDeletedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return items;
    }

    private static Instant toInstant(Timestamp ts) {
        return ts != null ? ts.toInstant() : null;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrashItemResponse> getTrashItems(String resourceType) {
        if (NAVIGATION.equalsIgnoreCase(resourceType)) {
            return jdbcTemplate.query(
                    "SELECT id, menu_key, title, deleted_at, deleted_by FROM cms_navigation_trash ORDER BY deleted_at DESC",
                    (rs, rowNum) -> {
                        String menu = "FOOTER".equals(rs.getString("menu_key")) ? "Footer" : "Header";
                        return TrashItemResponse.builder()
                                .id(rs.getString("id"))
                                .title(menu + " menu · " + rs.getString("title"))
                                .deletedAt(toInstant(rs.getTimestamp("deleted_at")))
                                .deletedBy(rs.getString("deleted_by"))
                                .build();
                    });
        }
        if (SERVICES.equalsIgnoreCase(resourceType)) {
            return getServiceTrashItems();
        }
        String table = getTableName(resourceType);
        String titleCol = getTitleColumn(resourceType);

        String sql = String.format("SELECT id, %s as title, deleted_at, deleted_by FROM %s WHERE deleted = true ORDER BY deleted_at DESC", titleCol, table);

        return jdbcTemplate.query(sql, (rs, rowNum) -> TrashItemResponse.builder()
                .id(rs.getString("id"))
                .title(rs.getString("title"))
                .deletedAt(toInstant(rs.getTimestamp("deleted_at")))
                .deletedBy(rs.getString("deleted_by"))
                .build());
    }

    @Override
    @Transactional
    public void restoreItem(String resourceType, String id) {
        if (NAVIGATION.equalsIgnoreCase(resourceType)) {
            navigationService.restoreTrashedItem(Long.parseLong(id));
            return;
        }
        if (SERVICES.equalsIgnoreCase(resourceType)) {
            restoreServiceItem(id);
            return;
        }
        String table = getTableName(resourceType);
        String sql = String.format("UPDATE %s SET deleted = false, deleted_at = null, deleted_by = null WHERE id = ?", table);
        jdbcTemplate.update(sql, Long.parseLong(id));
        evictPublicCache(resourceType);
    }

    @Override
    @Transactional
    public void deletePermanently(String resourceType, String id) {
        if (NAVIGATION.equalsIgnoreCase(resourceType)) {
            jdbcTemplate.update("DELETE FROM cms_navigation_trash WHERE id = ?", Long.parseLong(id));
            return;
        }
        if (SERVICES.equalsIgnoreCase(resourceType)) {
            deleteServiceItemPermanently(id);
            return;
        }
        String table = getTableName(resourceType);
        String sql = String.format("DELETE FROM %s WHERE id = ? AND deleted = true", table);
        jdbcTemplate.update(sql, Long.parseLong(id));
        evictPublicCache(resourceType);
    }

    @Override
    @Transactional
    public void clearTrash(String resourceType) {
        if (NAVIGATION.equalsIgnoreCase(resourceType)) {
            jdbcTemplate.update("DELETE FROM cms_navigation_trash");
            return;
        }
        if (SERVICES.equalsIgnoreCase(resourceType)) {
            jdbcTemplate.update("DELETE FROM service_faqs WHERE deleted = true");
            jdbcTemplate.update("DELETE FROM service_feature_cards WHERE deleted = true");
            evictServicesCaches();
            return;
        }
        String table = getTableName(resourceType);
        String sql = String.format("DELETE FROM %s WHERE deleted = true", table);
        jdbcTemplate.update(sql);
        evictPublicCache(resourceType);
    }

    private void restoreServiceItem(String prefixedId) {
        if (prefixedId.startsWith(FAQ_PREFIX)) {
            jdbcTemplate.update(
                    "UPDATE service_faqs SET deleted = false, deleted_at = null, deleted_by = null WHERE id = ?",
                    Long.parseLong(prefixedId.substring(FAQ_PREFIX.length())));
        } else if (prefixedId.startsWith(CARD_PREFIX)) {
            jdbcTemplate.update(
                    "UPDATE service_feature_cards SET deleted = false, deleted_at = null, deleted_by = null WHERE id = ?",
                    Long.parseLong(prefixedId.substring(CARD_PREFIX.length())));
        } else {
            throw new BadRequestException("Invalid service trash item id: " + prefixedId);
        }
        evictServicesCaches();
    }

    private void deleteServiceItemPermanently(String prefixedId) {
        if (prefixedId.startsWith(FAQ_PREFIX)) {
            jdbcTemplate.update(
                    "DELETE FROM service_faqs WHERE id = ? AND deleted = true",
                    Long.parseLong(prefixedId.substring(FAQ_PREFIX.length())));
        } else if (prefixedId.startsWith(CARD_PREFIX)) {
            jdbcTemplate.update(
                    "DELETE FROM service_feature_cards WHERE id = ? AND deleted = true",
                    Long.parseLong(prefixedId.substring(CARD_PREFIX.length())));
        } else {
            throw new BadRequestException("Invalid service trash item id: " + prefixedId);
        }
        evictServicesCaches();
    }
}
