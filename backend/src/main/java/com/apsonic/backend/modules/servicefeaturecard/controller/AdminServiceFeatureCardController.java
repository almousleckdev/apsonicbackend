package com.apsonic.backend.modules.servicefeaturecard.controller;

import com.apsonic.backend.modules.servicefeaturecard.dto.ServiceFeatureCardResponse;
import com.apsonic.backend.modules.servicefeaturecard.dto.ServiceFeatureCardUpsertRequest;
import com.apsonic.backend.modules.servicefeaturecard.service.ServiceFeatureCardService;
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
@RequestMapping("/api/v1/admin/service-feature-cards")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EDITOR')")
@Tag(name = "Admin Service Feature Cards", description = "Admin management endpoints for the Service page's feature-card list")
public class AdminServiceFeatureCardController {

    private final ServiceFeatureCardService serviceFeatureCardService;

    @GetMapping
    @Operation(summary = "Get all feature cards for admin editing")
    public ResponseEntity<ApiResponse<List<ServiceFeatureCardResponse>>> getCards() {
        List<ServiceFeatureCardResponse> cards = serviceFeatureCardService.getAdminCards();
        return ResponseEntity.ok(ApiResponse.success("Feature cards retrieved successfully", cards));
    }

    @PutMapping
    @Operation(summary = "Save the full feature-card list (creates, updates and reorders in one call)")
    public ResponseEntity<ApiResponse<List<ServiceFeatureCardResponse>>> saveCards(
            @Valid @RequestBody List<ServiceFeatureCardUpsertRequest> cards
    ) {
        List<ServiceFeatureCardResponse> saved = serviceFeatureCardService.saveCards(cards);
        return ResponseEntity.ok(ApiResponse.success("Feature cards saved successfully", saved));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete one feature card immediately (soft delete, recoverable from Trash)")
    public ResponseEntity<ApiResponse<Void>> deleteCard(@PathVariable Long id) {
        serviceFeatureCardService.deleteCard(id);
        return ResponseEntity.ok(ApiResponse.success("Feature card deleted successfully", null));
    }

    @PostMapping("/reset")
    @Operation(summary = "Replace the full feature-card list with the built-in defaults")
    public ResponseEntity<ApiResponse<List<ServiceFeatureCardResponse>>> resetToDefaults() {
        List<ServiceFeatureCardResponse> defaults = serviceFeatureCardService.resetToDefaults();
        return ResponseEntity.ok(ApiResponse.success("Feature cards reset to defaults", defaults));
    }
}
