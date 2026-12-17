package com.apsonic.backend.modules.servicefeaturecard.domain;

import com.apsonic.backend.shared.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "service_feature_cards", indexes = {
        @Index(name = "idx_service_feature_cards_display_order", columnList = "display_order")
})
@SQLRestriction("deleted = false")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceFeatureCard extends BaseEntity {

    /** The Category this card represents; its name and image are resolved from there, never stored here. */
    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(name = "description_en", columnDefinition = "TEXT")
    private String descriptionEn;

    @Column(name = "description_fr", columnDefinition = "TEXT")
    private String descriptionFr;

    @Column(name = "description_zh", columnDefinition = "TEXT")
    private String descriptionZh;

    @Column(name = "cta_text_en", length = 200)
    private String ctaTextEn;

    @Column(name = "cta_text_fr", length = 200)
    private String ctaTextFr;

    @Column(name = "cta_text_zh", length = 200)
    private String ctaTextZh;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;
}
