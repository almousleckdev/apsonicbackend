package com.apsonic.backend.modules.servicefaq.service.impl;

import com.apsonic.backend.modules.servicefaq.domain.ServiceFaq;
import com.apsonic.backend.modules.servicefaq.dto.ServiceFaqResponse;
import com.apsonic.backend.modules.servicefaq.dto.ServiceFaqUpsertRequest;
import com.apsonic.backend.modules.servicefaq.mapper.ServiceFaqMapper;
import com.apsonic.backend.modules.servicefaq.repository.ServiceFaqRepository;
import com.apsonic.backend.modules.servicefaq.service.ServiceFaqService;
import com.apsonic.backend.shared.exception.ResourceNotFoundException;
import com.apsonic.backend.shared.util.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceFaqServiceImpl implements ServiceFaqService {

    private static final String DEFAULTS_RESOURCE = "data/default-service-faqs.json";

    private final ServiceFaqRepository serviceFaqRepository;
    private final ServiceFaqMapper serviceFaqMapper;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = "publicServiceFaqs")
    public List<ServiceFaqResponse> getPublicFaqs() {
        return serviceFaqRepository.findAllByOrderByDisplayOrderAsc()
                .stream()
                .map(serviceFaqMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceFaqResponse> getAdminFaqs() {
        return getPublicFaqs();
    }

    @Override
    @Transactional
    @CacheEvict(value = "publicServiceFaqs", allEntries = true)
    public List<ServiceFaqResponse> saveFaqs(List<ServiceFaqUpsertRequest> faqs) {
        List<ServiceFaq> saved = new ArrayList<>();
        int order = 0;
        for (ServiceFaqUpsertRequest item : faqs) {
            ServiceFaq entity = (item.getId() != null && !item.getId().isBlank())
                    ? serviceFaqRepository.findById(Long.parseLong(item.getId()))
                        .orElseThrow(() -> new ResourceNotFoundException("ServiceFaq", "id", item.getId()))
                    : new ServiceFaq();

            entity.setQuestionEn(item.getQuestionEn() != null ? item.getQuestionEn() : "");
            entity.setQuestionFr(item.getQuestionFr());
            entity.setQuestionZh(item.getQuestionZh());
            entity.setAnswerEn(item.getAnswerEn() != null ? item.getAnswerEn() : "");
            entity.setAnswerFr(item.getAnswerFr());
            entity.setAnswerZh(item.getAnswerZh());
            entity.setDisplayOrder(order++);

            saved.add(serviceFaqRepository.save(entity));
        }
        log.info("Saved {} service FAQs", saved.size());
        return saved.stream().map(serviceFaqMapper::toResponse).toList();
    }

    @Override
    @Transactional
    @CacheEvict(value = "publicServiceFaqs", allEntries = true)
    public void deleteFaq(Long id) {
        ServiceFaq faq = serviceFaqRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ServiceFaq", "id", String.valueOf(id)));
        faq.setDeleted(true);
        faq.setDeletedAt(Instant.now());
        faq.setDeletedBy(SecurityUtils.getCurrentUsername().orElse("system"));
        serviceFaqRepository.save(faq);
        log.info("Soft deleted service FAQ ID: {}", id);
    }

    @Override
    @Transactional
    @CacheEvict(value = "publicServiceFaqs", allEntries = true)
    public List<ServiceFaqResponse> resetToDefaults() {
        serviceFaqRepository.deleteAllHard();

        List<ServiceFaqUpsertRequest> defaults;
        try (InputStream in = new ClassPathResource(DEFAULTS_RESOURCE).getInputStream()) {
            defaults = objectMapper.readValue(in, new com.fasterxml.jackson.core.type.TypeReference<>() {});
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load default service FAQs", e);
        }

        List<ServiceFaq> inserted = new ArrayList<>();
        for (ServiceFaqUpsertRequest item : defaults) {
            inserted.add(serviceFaqRepository.save(ServiceFaq.builder()
                    .questionEn(item.getQuestionEn())
                    .questionFr(item.getQuestionFr())
                    .questionZh(item.getQuestionZh())
                    .answerEn(item.getAnswerEn())
                    .answerFr(item.getAnswerFr())
                    .answerZh(item.getAnswerZh())
                    .displayOrder(inserted.size())
                    .build()));
        }
        log.info("Reset service FAQs to {} defaults", inserted.size());
        return inserted.stream().map(serviceFaqMapper::toResponse).toList();
    }
}
