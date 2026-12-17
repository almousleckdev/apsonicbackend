package com.apsonic.backend.modules.servicefeaturecard.mapper;

import com.apsonic.backend.modules.servicefeaturecard.domain.ServiceFeatureCard;
import com.apsonic.backend.modules.servicefeaturecard.dto.ServiceFeatureCardResponse;
import org.springframework.stereotype.Component;

@Component
public class ServiceFeatureCardMapper {

    public ServiceFeatureCardResponse toResponse(ServiceFeatureCard card) {
        if (card == null) return null;
        return ServiceFeatureCardResponse.builder()
                .id(String.valueOf(card.getId()))
                .categoryId(card.getCategoryId())
                .descriptionEn(card.getDescriptionEn())
                .descriptionFr(card.getDescriptionFr())
                .descriptionZh(card.getDescriptionZh())
                .ctaTextEn(card.getCtaTextEn())
                .ctaTextFr(card.getCtaTextFr())
                .ctaTextZh(card.getCtaTextZh())
                .displayOrder(card.getDisplayOrder())
                .build();
    }
}
