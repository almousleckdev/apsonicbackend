package com.apsonic.backend.modules.product.service.impl;

import com.apsonic.backend.modules.category.domain.Category;
import com.apsonic.backend.modules.category.repository.CategoryRepository;
import com.apsonic.backend.modules.page.document.DocumentCheck;
import com.apsonic.backend.modules.page.document.DocumentValidator;
import com.apsonic.backend.modules.product.domain.Product;
import com.apsonic.backend.modules.product.dto.*;
import com.apsonic.backend.modules.product.mapper.ProductMapper;
import com.apsonic.backend.modules.product.repository.ProductRepository;
import com.apsonic.backend.modules.product.service.ProductService;
import com.apsonic.backend.shared.api.ValidationError;
import com.apsonic.backend.shared.exception.ResourceNotFoundException;
import com.apsonic.backend.shared.exception.ValidationFailedException;
import com.apsonic.backend.shared.upload.UploadedFileCleanupService;
import com.apsonic.backend.shared.util.IdOrSlugLookup;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductMapper productMapper;
    private final UploadedFileCleanupService uploadedFileCleanupService;
    private final DocumentValidator documentValidator;

    /**
     * Validates a product's free-form section list with the same validator /admin/pages uses, by wrapping it in a
     * throwaway page document (a product has no meta/seo of its own, so both are empty).
     */
    private JsonNode normalizeCustomSections(JsonNode sections) {
        JsonNode input = sections != null ? sections : JsonNodeFactory.instance.arrayNode();
        ObjectNode envelope = JsonNodeFactory.instance.objectNode();
        envelope.set("schemaVersion", IntNode.valueOf(DocumentValidator.SCHEMA_VERSION));
        envelope.set("meta", JsonNodeFactory.instance.objectNode());
        envelope.set("seo", JsonNodeFactory.instance.objectNode());
        envelope.set("sections", input);
        DocumentCheck check = documentValidator.check(envelope, DocumentValidator.Mode.DRAFT);
        if (check.hasErrors()) {
            List<ValidationError> errors = check.errors().stream()
                    .map(i -> new ValidationError(i.path(), i.message(), null))
                    .toList();
            throw new ValidationFailedException("One or more sections are invalid", errors);
        }
        return check.document().get("sections");
    }

    /** Drops blank entries and trims the rest; an admin's uploader can send a stray empty slot when a row is cleared. */
    private List<String> normalizeAestheticImages(List<String> images) {
        if (images == null) return new ArrayList<>();
        return images.stream()
                .filter(url -> url != null && !url.isBlank())
                .map(String::trim)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductListItemResponse> getPublicProducts(
            String catSlug, Integer displacement, String brand, String search, Pageable pageable
    ) {
        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> list = new ArrayList<>();
            list.add(cb.isTrue(root.get("active")));
            if (catSlug != null && !catSlug.isBlank() && !"all".equalsIgnoreCase(catSlug)) {
                list.add(cb.equal(root.get("category").get("slug"), catSlug.trim().toLowerCase()));
            }
            if (displacement != null) list.add(cb.equal(root.get("displacement"), displacement));
            if (brand != null && !brand.isBlank()) list.add(cb.equal(root.get("brand"), brand.trim().toLowerCase()));
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                list.add(cb.or(cb.like(cb.lower(root.get("modelName")), pattern), cb.like(cb.lower(root.get("brand")), pattern)));
            }
            return cb.and(list.toArray(new Predicate[0]));
        };
        return productRepository.findAll(spec, pageable).map(productMapper::toListItemResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductListItemResponse> getFeaturedProducts() {
        return productRepository.findByFeaturedTrueAndActiveTrueOrderByDisplayOrderAsc().stream()
                .map(productMapper::toListItemResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> getAvailableDisplacements() {
        return productRepository.findDistinctDisplacements();
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDetailResponse getProductByIdOrSlug(String idOrSlug, String locale) {
        Product product = idOrSlug.matches("\\d+")
                ? productRepository.findByIdWithDetails(Long.parseLong(idOrSlug))
                        .orElseThrow(() -> new ResourceNotFoundException("Product", "id", idOrSlug))
                : productRepository.findBySlugWithDetails(idOrSlug.trim().toLowerCase())
                        .orElseThrow(() -> new ResourceNotFoundException("Product", "slug", idOrSlug));

        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new ResourceNotFoundException("Product", "idOrSlug", idOrSlug);
        }

        return productMapper.toDetailResponse(product, locale);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDetailResponse getProductDetailForAdmin(String idOrSlug) {
        Product product = findProductEntity(idOrSlug, true);
        return productMapper.toDetailResponse(product, "en");
    }

    @Override
    @Transactional
    public void incrementViewsCount(Long id) {
        productRepository.incrementViewsCount(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductListItemResponse> getAllProductsForAdmin(
            String catSlug, String brand, String search, Pageable pageable
    ) {
        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> list = new ArrayList<>();
            if (catSlug != null && !catSlug.isBlank()) {
                list.add(cb.equal(root.get("category").get("slug"), catSlug.trim().toLowerCase()));
            }
            if (brand != null && !brand.isBlank()) list.add(cb.equal(root.get("brand"), brand.trim().toLowerCase()));
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                list.add(cb.or(cb.like(cb.lower(root.get("modelName")), pattern), cb.like(cb.lower(root.get("slug")), pattern)));
            }
            return cb.and(list.toArray(new Predicate[0]));
        };
        return productRepository.findAll(spec, pageable).map(productMapper::toListItemResponse);
    }

    @Override
    @Transactional
    public ProductDetailResponse createProduct(CreateProductRequest request) {
        String slug = generateUniqueSlug(request.getSlug(), request.getModelName());
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", "id", request.getCategoryId()));

        Product product = Product.builder()
                .slug(slug).modelName(request.getModelName())
                .modelNameFr(request.getModelNameFr()).modelNameZh(request.getModelNameZh()).category(category)
                .brand(request.getBrand() != null ? request.getBrand().trim().toLowerCase() : "apsonic")
                .displacement(request.getDisplacement()).coverImageUrl(request.getCoverImageUrl())
                .heroImageUrl(request.getHeroImageUrl()).performanceImageUrl(request.getPerformanceImageUrl())
                .performanceTitle(request.getPerformanceTitle())
                .performanceTitleFr(request.getPerformanceTitleFr()).performanceTitleZh(request.getPerformanceTitleZh())
                .performanceSubtitle(request.getPerformanceSubtitle())
                .performanceSubtitleFr(request.getPerformanceSubtitleFr()).performanceSubtitleZh(request.getPerformanceSubtitleZh())
                .storyTitle(request.getStoryTitle()).storyTitleFr(request.getStoryTitleFr()).storyTitleZh(request.getStoryTitleZh())
                .storyDescription(request.getStoryDescription())
                .storyDescriptionFr(request.getStoryDescriptionFr()).storyDescriptionZh(request.getStoryDescriptionZh())
                .storyBackgroundImage(request.getStoryBackgroundImage())
                .aestheticTitle(request.getAestheticTitle())
                .aestheticTitleFr(request.getAestheticTitleFr()).aestheticTitleZh(request.getAestheticTitleZh())
                .aestheticSubtitle(request.getAestheticSubtitle())
                .aestheticSubtitleFr(request.getAestheticSubtitleFr()).aestheticSubtitleZh(request.getAestheticSubtitleZh())
                .aestheticBgImage(request.getAestheticBgImage())
                .aestheticImages(normalizeAestheticImages(request.getAestheticImages()))
                .featured(Boolean.TRUE.equals(request.getFeatured())).active(request.getActive() != null ? request.getActive() : true)
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 0).viewsCount(0L)
                .customSections(normalizeCustomSections(request.getCustomSections()))
                .build();

        mapProductChildren(product, request.getColors(), request.getSpecBanners(), request.getPerformanceCards(), request.getSpecs(), request.getReviews());
        return productMapper.toDetailResponse(productRepository.save(product), "en");
    }

    @Override
    @Transactional
    public ProductDetailResponse updateProduct(String idOrSlug, UpdateProductRequest request) {
        Product product = findProductEntity(idOrSlug, true);
        Set<String> imagesBefore = collectImageUrls(product);

        if (request.getCategoryId() != null) {
            Category category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category", "id", request.getCategoryId()));
            product.setCategory(category);
        }

        applyProductUpdates(product, request);
        ProductDetailResponse response = productMapper.toDetailResponse(productRepository.save(product), "en");
        // A picture the admin just replaced or removed would otherwise sit in /uploads forever, unreferenced.
        uploadedFileCleanupService.deleteReplaced(imagesBefore, collectImageUrls(product));
        return response;
    }

    /** Every image URL currently set on a product: the single-picture fields plus each colour's and banner's own. */
    private Set<String> collectImageUrls(Product p) {
        Set<String> urls = new HashSet<>();
        urls.add(p.getCoverImageUrl());
        urls.add(p.getHeroImageUrl());
        urls.add(p.getPerformanceImageUrl());
        urls.add(p.getStoryBackgroundImage());
        urls.add(p.getAestheticBgImage());
        urls.addAll(p.getAestheticImages());
        p.getColors().forEach(c -> urls.add(c.getImageUrl()));
        p.getSpecBanners().forEach(b -> urls.add(b.getImageUrl()));
        p.getPerformanceCards().forEach(c -> urls.add(c.getImageUrl()));
        urls.remove(null);
        return urls;
    }

    @Override
    @Transactional
    public void deleteProduct(String idOrSlug) {
        Product product = findProductEntity(idOrSlug, false);
        product.setDeleted(true);
        product.setDeletedAt(java.time.Instant.now());
        product.setDeletedBy(com.apsonic.backend.shared.util.SecurityUtils.getCurrentUsername().orElse("system"));
        productRepository.save(product);
    }

    @Override
    @Transactional
    public ProductDetailResponse toggleActiveStatus(String idOrSlug, Boolean active) {
        Product product = findProductEntity(idOrSlug, false);
        product.setActive(active != null ? active : !Boolean.TRUE.equals(product.getActive()));
        return productMapper.toDetailResponse(productRepository.save(product), "en");
    }

    @Override
    @Transactional
    public ProductDetailResponse toggleFeaturedStatus(String idOrSlug, Boolean featured) {
        Product product = findProductEntity(idOrSlug, false);
        product.setFeatured(featured != null ? featured : !Boolean.TRUE.equals(product.getFeatured()));
        return productMapper.toDetailResponse(productRepository.save(product), "en");
    }

    private Product findProductEntity(String idOrSlug, boolean withDetails) {
        return IdOrSlugLookup.resolve(idOrSlug, "Product",
                withDetails ? productRepository::findByIdWithDetails : productRepository::findById,
                withDetails
                        ? slug -> productRepository.findBySlugWithDetails(slug.toLowerCase())
                        : slug -> productRepository.findBySlug(slug.toLowerCase()));
    }

    private void applyProductUpdates(Product p, UpdateProductRequest req) {
        if (req.getModelName() != null) p.setModelName(req.getModelName());
        if (req.getModelNameFr() != null) p.setModelNameFr(req.getModelNameFr());
        if (req.getModelNameZh() != null) p.setModelNameZh(req.getModelNameZh());
        if (req.getBrand() != null) p.setBrand(req.getBrand().trim().toLowerCase());
        if (req.getDisplacement() != null) p.setDisplacement(req.getDisplacement());
        if (req.getCoverImageUrl() != null) p.setCoverImageUrl(req.getCoverImageUrl());
        if (req.getHeroImageUrl() != null) p.setHeroImageUrl(req.getHeroImageUrl());
        if (req.getPerformanceImageUrl() != null) p.setPerformanceImageUrl(req.getPerformanceImageUrl());
        if (req.getPerformanceTitle() != null) p.setPerformanceTitle(req.getPerformanceTitle());
        if (req.getPerformanceTitleFr() != null) p.setPerformanceTitleFr(req.getPerformanceTitleFr());
        if (req.getPerformanceTitleZh() != null) p.setPerformanceTitleZh(req.getPerformanceTitleZh());
        if (req.getPerformanceSubtitle() != null) p.setPerformanceSubtitle(req.getPerformanceSubtitle());
        if (req.getPerformanceSubtitleFr() != null) p.setPerformanceSubtitleFr(req.getPerformanceSubtitleFr());
        if (req.getPerformanceSubtitleZh() != null) p.setPerformanceSubtitleZh(req.getPerformanceSubtitleZh());
        if (req.getStoryTitle() != null) p.setStoryTitle(req.getStoryTitle());
        if (req.getStoryTitleFr() != null) p.setStoryTitleFr(req.getStoryTitleFr());
        if (req.getStoryTitleZh() != null) p.setStoryTitleZh(req.getStoryTitleZh());
        if (req.getStoryDescription() != null) p.setStoryDescription(req.getStoryDescription());
        if (req.getStoryDescriptionFr() != null) p.setStoryDescriptionFr(req.getStoryDescriptionFr());
        if (req.getStoryDescriptionZh() != null) p.setStoryDescriptionZh(req.getStoryDescriptionZh());
        if (req.getStoryBackgroundImage() != null) p.setStoryBackgroundImage(req.getStoryBackgroundImage());
        if (req.getAestheticTitle() != null) p.setAestheticTitle(req.getAestheticTitle());
        if (req.getAestheticTitleFr() != null) p.setAestheticTitleFr(req.getAestheticTitleFr());
        if (req.getAestheticTitleZh() != null) p.setAestheticTitleZh(req.getAestheticTitleZh());
        if (req.getAestheticSubtitle() != null) p.setAestheticSubtitle(req.getAestheticSubtitle());
        if (req.getAestheticSubtitleFr() != null) p.setAestheticSubtitleFr(req.getAestheticSubtitleFr());
        if (req.getAestheticSubtitleZh() != null) p.setAestheticSubtitleZh(req.getAestheticSubtitleZh());
        if (req.getAestheticBgImage() != null) p.setAestheticBgImage(req.getAestheticBgImage());
        if (req.getCustomSections() != null) p.setCustomSections(normalizeCustomSections(req.getCustomSections()));
        if (req.getAestheticImages() != null) p.setAestheticImages(normalizeAestheticImages(req.getAestheticImages()));
        if (req.getFeatured() != null) p.setFeatured(req.getFeatured());
        if (req.getActive() != null) p.setActive(req.getActive());
        if (req.getDisplayOrder() != null) p.setDisplayOrder(req.getDisplayOrder());

        if (req.getColors() != null) {
            p.clearColors();
            req.getColors().forEach(c -> p.addColor(productMapper.toColorEntity(c)));
        }
        if (req.getSpecBanners() != null) {
            p.clearSpecBanners();
            req.getSpecBanners().forEach(b -> p.addSpecBanner(productMapper.toSpecBannerEntity(b)));
        }
        if (req.getPerformanceCards() != null) {
            p.clearPerformanceCards();
            req.getPerformanceCards().forEach(c -> p.addPerformanceCard(productMapper.toPerformanceCardEntity(c)));
        }
        if (req.getSpecs() != null) {
            p.clearSpecs();
            req.getSpecs().forEach(s -> p.addSpec(productMapper.toSpecEntity(s)));
        }
        if (req.getReviews() != null) {
            p.clearReviews();
            req.getReviews().forEach(r -> p.addReview(productMapper.toReviewEntity(r)));
        }
    }

    private void mapProductChildren(Product p, List<ProductColorDto> c, List<ProductSpecBannerDto> b, List<ProductPerformanceCardDto> pc, List<ProductSpecDto> s, List<ProductReviewDto> r) {
        if (c != null) c.forEach(item -> p.addColor(productMapper.toColorEntity(item)));
        if (b != null) b.forEach(item -> p.addSpecBanner(productMapper.toSpecBannerEntity(item)));
        if (pc != null) pc.forEach(item -> p.addPerformanceCard(productMapper.toPerformanceCardEntity(item)));
        if (s != null) s.forEach(item -> p.addSpec(productMapper.toSpecEntity(item)));
        if (r != null) r.forEach(item -> p.addReview(productMapper.toReviewEntity(item)));
    }

    private String generateUniqueSlug(String customSlug, String modelName) {
        String base = (customSlug != null && !customSlug.isBlank())
                ? customSlug.trim().toLowerCase().replaceAll("[^a-z0-9]+", "-")
                : modelName.trim().toLowerCase().replaceAll("[^a-z0-9]+", "-");
        base = base.replaceAll("^-+|-+$", "");
        if (base.isEmpty()) base = "product";

        String candidate = base;
        int attempts = 0;
        while (productRepository.slugTakenIncludingDeleted(candidate) && attempts < 10) {
            candidate = base + "-" + UUID.randomUUID().toString().substring(0, 6);
            attempts++;
        }
        return candidate;
    }
}
