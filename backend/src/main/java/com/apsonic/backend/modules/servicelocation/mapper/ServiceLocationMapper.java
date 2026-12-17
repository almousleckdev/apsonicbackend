package com.apsonic.backend.modules.servicelocation.mapper;

import com.apsonic.backend.modules.servicelocation.domain.ServiceLocation;
import com.apsonic.backend.modules.servicelocation.dto.ServiceLocationResponse;
import org.springframework.stereotype.Component;

@Component
public class ServiceLocationMapper {

    public ServiceLocationResponse toResponse(ServiceLocation location) {
        if (location == null) return null;
        return ServiceLocationResponse.builder()
                .id(String.valueOf(location.getId()))
                .name(location.getName())
                .type(location.getType())
                .country(location.getCountry())
                .city(location.getCity())
                .address(location.getAddress())
                .phone(location.getPhone())
                .email(location.getEmail())
                .workingHours(location.getWorkingHours())
                .mapEmbedUrl(location.getMapEmbedUrl())
                .lat(location.getLat())
                .lng(location.getLng())
                .active(location.getActive())
                .showOnHomepage(location.getShowOnHomepage())
                .displayOrder(location.getDisplayOrder())
                .build();
    }
}
