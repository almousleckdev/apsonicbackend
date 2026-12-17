package com.apsonic.backend.modules.servicelocation.service.impl;

import com.apsonic.backend.modules.servicelocation.domain.ServiceLocation;
import com.apsonic.backend.modules.servicelocation.dto.ServiceLocationResponse;
import com.apsonic.backend.modules.servicelocation.dto.ServiceLocationUpsertRequest;
import com.apsonic.backend.modules.servicelocation.mapper.ServiceLocationMapper;
import com.apsonic.backend.modules.servicelocation.repository.ServiceLocationRepository;
import com.apsonic.backend.modules.servicelocation.service.ServiceLocationService;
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
public class ServiceLocationServiceImpl implements ServiceLocationService {

    private static final String DEFAULTS_RESOURCE = "data/default-service-locations.json";

    private final ServiceLocationRepository serviceLocationRepository;
    private final ServiceLocationMapper serviceLocationMapper;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = "publicServiceLocations")
    public List<ServiceLocationResponse> getPublicLocations() {
        return serviceLocationRepository.findAllByActiveTrueOrderByDisplayOrderAsc()
                .stream()
                .map(serviceLocationMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceLocationResponse> getAdminLocations() {
        return serviceLocationRepository.findAllByOrderByDisplayOrderAsc()
                .stream()
                .map(serviceLocationMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    @CacheEvict(value = "publicServiceLocations", allEntries = true)
    public List<ServiceLocationResponse> saveLocations(List<ServiceLocationUpsertRequest> locations) {
        List<ServiceLocation> saved = new ArrayList<>();
        int order = 0;
        for (ServiceLocationUpsertRequest item : locations) {
            ServiceLocation entity = (item.getId() != null && !item.getId().isBlank())
                    ? serviceLocationRepository.findById(Long.parseLong(item.getId()))
                        .orElseThrow(() -> new ResourceNotFoundException("ServiceLocation", "id", item.getId()))
                    : new ServiceLocation();

            entity.setName(item.getName());
            entity.setType(item.getType() != null ? item.getType() : "dealer");
            entity.setCountry(item.getCountry());
            entity.setCity(item.getCity());
            entity.setAddress(item.getAddress());
            entity.setPhone(item.getPhone());
            entity.setEmail(item.getEmail());
            entity.setWorkingHours(item.getWorkingHours());
            entity.setMapEmbedUrl(item.getMapEmbedUrl());
            entity.setLat(item.getLat());
            entity.setLng(item.getLng());
            entity.setActive(item.getActive() != null ? item.getActive() : true);
            entity.setShowOnHomepage(item.getShowOnHomepage());
            entity.setDisplayOrder(order++);

            saved.add(serviceLocationRepository.save(entity));
        }
        log.info("Saved {} service locations", saved.size());
        return saved.stream().map(serviceLocationMapper::toResponse).toList();
    }

    @Override
    @Transactional
    @CacheEvict(value = "publicServiceLocations", allEntries = true)
    public void deleteLocation(Long id) {
        ServiceLocation location = serviceLocationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ServiceLocation", "id", String.valueOf(id)));
        location.setDeleted(true);
        location.setDeletedAt(Instant.now());
        location.setDeletedBy(SecurityUtils.getCurrentUsername().orElse("system"));
        serviceLocationRepository.save(location);
        log.info("Soft deleted service location ID: {}", id);
    }

    @Override
    @Transactional
    @CacheEvict(value = "publicServiceLocations", allEntries = true)
    public List<ServiceLocationResponse> resetToDefaults() {
        serviceLocationRepository.deleteAllHard();

        List<ServiceLocationUpsertRequest> defaults;
        try (InputStream in = new ClassPathResource(DEFAULTS_RESOURCE).getInputStream()) {
            defaults = objectMapper.readValue(in, new com.fasterxml.jackson.core.type.TypeReference<>() {});
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load default service locations", e);
        }

        List<ServiceLocation> inserted = new ArrayList<>();
        for (ServiceLocationUpsertRequest item : defaults) {
            inserted.add(serviceLocationRepository.save(ServiceLocation.builder()
                    .name(item.getName())
                    .type(item.getType())
                    .country(item.getCountry())
                    .city(item.getCity())
                    .address(item.getAddress())
                    .phone(item.getPhone())
                    .email(item.getEmail())
                    .workingHours(item.getWorkingHours())
                    .mapEmbedUrl(item.getMapEmbedUrl())
                    .lat(item.getLat())
                    .lng(item.getLng())
                    .active(item.getActive() != null ? item.getActive() : true)
                    .showOnHomepage(item.getShowOnHomepage())
                    .displayOrder(inserted.size())
                    .build()));
        }
        log.info("Reset service locations to {} defaults", inserted.size());
        return inserted.stream().map(serviceLocationMapper::toResponse).toList();
    }
}
