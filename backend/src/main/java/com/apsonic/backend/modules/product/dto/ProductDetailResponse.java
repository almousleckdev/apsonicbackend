package com.apsonic.backend.modules.product.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductDetailResponse {
    private Long id;
    private String slug;
    private String modelName;
    private String modelNameFr;
    private String modelNameZh;
    private String brand;
    private String categorySlug;
    private String categoryName;
    private Integer displacement;
    private String coverImageUrl;
    private String heroImageUrl;
    private String performanceImageUrl;
    private String performanceTitle;
    private String performanceTitleFr;
    private String performanceTitleZh;
    private String performanceSubtitle;
    private String performanceSubtitleFr;
    private String performanceSubtitleZh;
    private String storyTitle;
    private String storyTitleFr;
    private String storyTitleZh;
    private String storyDescription;
    private String storyDescriptionFr;
    private String storyDescriptionZh;
    private String storyBackgroundImage;
    private String aestheticTitle;
    private String aestheticTitleFr;
    private String aestheticTitleZh;
    private String aestheticSubtitle;
    private String aestheticSubtitleFr;
    private String aestheticSubtitleZh;
    private String aestheticBgImage;

    @Builder.Default
    private List<String> aestheticImages = new ArrayList<>();

    private Boolean featured;
    private Boolean active;
    private Integer displayOrder;
    private Long viewsCount;

    @Builder.Default
    private List<ProductColorDto> colors = new ArrayList<>();

    @Builder.Default
    private List<ProductSpecBannerDto> specBanners = new ArrayList<>();

    @Builder.Default
    private List<ProductPerformanceCardDto> performanceCards = new ArrayList<>();

    @Builder.Default
    private List<ProductSpecDto> specs = new ArrayList<>();

    @Builder.Default
    private List<ProductReviewDto> reviews = new ArrayList<>();

    private com.fasterxml.jackson.databind.JsonNode customSections;
}
