package com.apsonic.backend.modules.servicefeaturecard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceFeatureCardResponse {
    private String id;
    private Long categoryId;
    private String descriptionEn;
    private String descriptionFr;
    private String descriptionZh;
    private String ctaTextEn;
    private String ctaTextFr;
    private String ctaTextZh;
    private Integer displayOrder;
}
