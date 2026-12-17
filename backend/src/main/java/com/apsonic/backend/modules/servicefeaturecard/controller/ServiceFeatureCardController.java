package com.apsonic.backend.modules.servicefeaturecard.controller;

import com.apsonic.backend.modules.servicefeaturecard.dto.ServiceFeatureCardResponse;
import com.apsonic.backend.modules.servicefeaturecard.service.ServiceFeatureCardService;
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
@RequestMapping("/api/v1/service-feature-cards")
@RequiredArgsConstructor
@Tag(name = "Service Feature Cards", description = "Public endpoint for the Service page's feature-card list")
public class ServiceFeatureCardController {

    private final ServiceFeatureCardService serviceFeatureCardService;

    @GetMapping
    @Operation(summary = "Get all feature cards")
    public ResponseEntity<ApiResponse<List<ServiceFeatureCardResponse>>> getCards() {
        List<ServiceFeatureCardResponse> cards = serviceFeatureCardService.getPublicCards();
        return ResponseEntity.ok(ApiResponse.success("Feature cards retrieved successfully", cards));
    }
}
