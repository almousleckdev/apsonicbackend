package com.apsonic.backend.modules.cms.service.impl;

import com.apsonic.backend.modules.cms.domain.SystemConfig;
import com.apsonic.backend.modules.cms.dto.CmsConfigRequest;
import com.apsonic.backend.modules.cms.dto.CmsConfigResponse;
import com.apsonic.backend.modules.cms.repository.SystemConfigRepository;
import com.apsonic.backend.modules.cms.service.SystemConfigService;
import com.apsonic.backend.shared.exception.ResourceNotFoundException;
import com.apsonic.backend.shared.upload.UploadedFileCleanupService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;

@Service
@RequiredArgsConstructor
public class SystemConfigServiceImpl implements SystemConfigService {

    private final SystemConfigRepository systemConfigRepository;
    private final UploadedFileCleanupService uploadedFileCleanupService;

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = "cmsConfigs", key = "#configKey")
    public CmsConfigResponse getConfig(String configKey) {
        SystemConfig config = systemConfigRepository.findByConfigKey(configKey)
                .orElseThrow(() -> new ResourceNotFoundException("SystemConfig", "configKey", configKey));
        
        return CmsConfigResponse.builder()
                .configKey(config.getConfigKey())
                .configValue(config.getConfigValue())
                .description(config.getDescription())
                .build();
    }

    @Override
    @Transactional
    @CacheEvict(value = "cmsConfigs", key = "#configKey")
    public CmsConfigResponse saveConfig(String configKey, CmsConfigRequest request) {
        SystemConfig config = systemConfigRepository.findByConfigKey(configKey)
                .orElseGet(() -> {
                    SystemConfig newConfig = new SystemConfig();
                    newConfig.setConfigKey(configKey);
                    return newConfig;
                });
        String valueBefore = config.getConfigValue();

        config.setConfigValue(request.getConfigValue());
        if (request.getDescription() != null) {
            config.setDescription(request.getDescription());
        }

        SystemConfig savedConfig = systemConfigRepository.save(config);
        // Config values here are opaque JSON blobs (homepage layout, a navigation menu, ...) that can embed
        // uploaded picture URLs at any depth; a picture the admin just replaced would otherwise sit in
        // /uploads forever, unreferenced.
        uploadedFileCleanupService.deleteOrphanedFromText(valueBefore, savedConfig.getConfigValue());

        return CmsConfigResponse.builder()
                .configKey(savedConfig.getConfigKey())
                .configValue(savedConfig.getConfigValue())
                .description(savedConfig.getDescription())
                .build();
    }
}
