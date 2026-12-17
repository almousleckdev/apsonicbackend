package com.apsonic.backend.modules.servicelocation.controller;

import com.apsonic.backend.modules.servicelocation.dto.ServiceLocationResponse;
import com.apsonic.backend.modules.servicelocation.dto.ServiceLocationUpsertRequest;
import com.apsonic.backend.modules.servicelocation.service.ServiceLocationService;
import com.apsonic.backend.shared.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/service-locations")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EDITOR')")
@Tag(name = "Admin Service Locations", description = "Admin management endpoints for offices, dealers and service points")
public class AdminServiceLocationController {

    private final ServiceLocationService serviceLocationService;

    @GetMapping
    @Operation(summary = "Get all locations for admin editing")
    public ResponseEntity<ApiResponse<List<ServiceLocationResponse>>> getLocations() {
        List<ServiceLocationResponse> locations = serviceLocationService.getAdminLocations();
        return ResponseEntity.ok(ApiResponse.success("Locations retrieved successfully", locations));
    }

    @PutMapping
    @Operation(summary = "Save the full locations list (creates, updates and reorders in one call)")
    public ResponseEntity<ApiResponse<List<ServiceLocationResponse>>> saveLocations(
            @Valid @RequestBody List<ServiceLocationUpsertRequest> locations
    ) {
        List<ServiceLocationResponse> saved = serviceLocationService.saveLocations(locations);
        return ResponseEntity.ok(ApiResponse.success("Locations saved successfully", saved));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete one location immediately (soft delete, recoverable from Trash)")
    public ResponseEntity<ApiResponse<Void>> deleteLocation(@PathVariable Long id) {
        serviceLocationService.deleteLocation(id);
        return ResponseEntity.ok(ApiResponse.success("Location deleted successfully", null));
    }

    @PostMapping("/reset")
    @Operation(summary = "Replace the full locations list with the built-in defaults")
    public ResponseEntity<ApiResponse<List<ServiceLocationResponse>>> resetToDefaults() {
        List<ServiceLocationResponse> defaults = serviceLocationService.resetToDefaults();
        return ResponseEntity.ok(ApiResponse.success("Locations reset to defaults", defaults));
    }
}
