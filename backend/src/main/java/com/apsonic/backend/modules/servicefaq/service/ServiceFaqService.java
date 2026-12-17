package com.apsonic.backend.modules.servicefaq.service;

import com.apsonic.backend.modules.servicefaq.dto.ServiceFaqResponse;
import com.apsonic.backend.modules.servicefaq.dto.ServiceFaqUpsertRequest;

import java.util.List;

public interface ServiceFaqService {
    List<ServiceFaqResponse> getPublicFaqs();
    List<ServiceFaqResponse> getAdminFaqs();
    List<ServiceFaqResponse> saveFaqs(List<ServiceFaqUpsertRequest> faqs);
    void deleteFaq(Long id);
    List<ServiceFaqResponse> resetToDefaults();
}
