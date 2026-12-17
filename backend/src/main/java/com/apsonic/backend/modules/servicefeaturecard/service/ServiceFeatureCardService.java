package com.apsonic.backend.modules.servicefeaturecard.service;

import com.apsonic.backend.modules.servicefeaturecard.dto.ServiceFeatureCardResponse;
import com.apsonic.backend.modules.servicefeaturecard.dto.ServiceFeatureCardUpsertRequest;

import java.util.List;

public interface ServiceFeatureCardService {
    List<ServiceFeatureCardResponse> getPublicCards();
    List<ServiceFeatureCardResponse> getAdminCards();
    List<ServiceFeatureCardResponse> saveCards(List<ServiceFeatureCardUpsertRequest> cards);
    void deleteCard(Long id);
    List<ServiceFeatureCardResponse> resetToDefaults();
}
