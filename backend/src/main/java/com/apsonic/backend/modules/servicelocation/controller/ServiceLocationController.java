package com.apsonic.backend.modules.servicelocation.controller;

import com.apsonic.backend.modules.servicelocation.dto.ServiceLocationResponse;
import com.apsonic.backend.modules.servicelocation.service.ServiceLocationService;
import com.apsonic.backend.shared.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/service-locations")
@RequiredArgsConstructor
@Tag(name = "Service Locations", description = "Public endpoints for offices, dealers and service points")
public class ServiceLocationController {

    private final ServiceLocationService serviceLocationService;

    @GetMapping
    @Operation(summary = "Get all active locations")
    public ResponseEntity<ApiResponse<List<ServiceLocationResponse>>> getLocations() {
        List<ServiceLocationResponse> locations = serviceLocationService.getPublicLocations();
        return ResponseEntity.ok(ApiResponse.success("Locations retrieved successfully", locations));
    }
}
