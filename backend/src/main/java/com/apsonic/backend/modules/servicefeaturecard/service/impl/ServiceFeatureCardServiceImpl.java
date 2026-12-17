package com.apsonic.backend.modules.servicefeaturecard.service.impl;

import com.apsonic.backend.modules.servicefeaturecard.domain.ServiceFeatureCard;
import com.apsonic.backend.modules.servicefeaturecard.dto.ServiceFeatureCardResponse;
import com.apsonic.backend.modules.servicefeaturecard.dto.ServiceFeatureCardUpsertRequest;
import com.apsonic.backend.modules.servicefeaturecard.mapper.ServiceFeatureCardMapper;
import com.apsonic.backend.modules.servicefeaturecard.repository.ServiceFeatureCardRepository;
import com.apsonic.backend.modules.servicefeaturecard.service.ServiceFeatureCardService;
import com.apsonic.backend.shared.exception.ResourceNotFoundException;
import com.apsonic.backend.shared.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceFeatureCardServiceImpl implements ServiceFeatureCardService {

    private final ServiceFeatureCardRepository serviceFeatureCardRepository;
    private final ServiceFeatureCardMapper serviceFeatureCardMapper;

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = "publicServiceFeatureCards")
    public List<ServiceFeatureCardResponse> getPublicCards() {
        return serviceFeatureCardRepository.findAllByOrderByDisplayOrderAsc()
                .stream()
                .map(serviceFeatureCardMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceFeatureCardResponse> getAdminCards() {
        return getPublicCards();
    }

    @Override
    @Transactional
    @CacheEvict(value = "publicServiceFeatureCards", allEntries = true)
    public List<ServiceFeatureCardResponse> saveCards(List<ServiceFeatureCardUpsertRequest> cards) {
        List<ServiceFeatureCard> saved = new ArrayList<>();
        int order = 0;
        for (ServiceFeatureCardUpsertRequest item : cards) {
            ServiceFeatureCard entity = (item.getId() != null && !item.getId().isBlank())
                    ? serviceFeatureCardRepository.findById(Long.parseLong(item.getId()))
                        .orElseThrow(() -> new ResourceNotFoundException("ServiceFeatureCard", "id", item.getId()))
                    : new ServiceFeatureCard();

            entity.setCategoryId(item.getCategoryId());
            entity.setDescriptionEn(item.getDescriptionEn());
            entity.setDescriptionFr(item.getDescriptionFr());
            entity.setDescriptionZh(item.getDescriptionZh());
            entity.setCtaTextEn(item.getCtaTextEn());
            entity.setCtaTextFr(item.getCtaTextFr());
            entity.setCtaTextZh(item.getCtaTextZh());
            entity.setDisplayOrder(order++);

            saved.add(serviceFeatureCardRepository.save(entity));
        }
        log.info("Saved {} service feature cards", saved.size());
        return saved.stream().map(serviceFeatureCardMapper::toResponse).toList();
    }

    @Override
    @Transactional
    @CacheEvict(value = "publicServiceFeatureCards", allEntries = true)
    public void deleteCard(Long id) {
        ServiceFeatureCard card = serviceFeatureCardRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ServiceFeatureCard", "id", String.valueOf(id)));
        card.setDeleted(true);
        card.setDeletedAt(Instant.now());
        card.setDeletedBy(SecurityUtils.getCurrentUsername().orElse("system"));
        serviceFeatureCardRepository.save(card);
        log.info("Soft deleted service feature card ID: {}", id);
    }

    @Override
    @Transactional
    @CacheEvict(value = "publicServiceFeatureCards", allEntries = true)
    public List<ServiceFeatureCardResponse> resetToDefaults() {
        // No default cards ship: a card must reference a real category id, which doesn't exist until
        // the backend has categories. Resetting just clears whatever the admin has added.
        serviceFeatureCardRepository.deleteAllHard();
        log.info("Reset service feature cards to 0 defaults");
        return Collections.emptyList();
    }
}
