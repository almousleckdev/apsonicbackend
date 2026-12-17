package com.apsonic.backend.modules.servicelocation.service;

import com.apsonic.backend.modules.servicelocation.dto.ServiceLocationResponse;
import com.apsonic.backend.modules.servicelocation.dto.ServiceLocationUpsertRequest;

import java.util.List;

public interface ServiceLocationService {
    List<ServiceLocationResponse> getPublicLocations();
    List<ServiceLocationResponse> getAdminLocations();
    List<ServiceLocationResponse> saveLocations(List<ServiceLocationUpsertRequest> locations);
    void deleteLocation(Long id);
    List<ServiceLocationResponse> resetToDefaults();
}
