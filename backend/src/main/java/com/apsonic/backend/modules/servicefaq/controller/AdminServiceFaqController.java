package com.apsonic.backend.modules.servicefaq.controller;

import com.apsonic.backend.modules.servicefaq.dto.ServiceFaqResponse;
import com.apsonic.backend.modules.servicefaq.dto.ServiceFaqUpsertRequest;
import com.apsonic.backend.modules.servicefaq.service.ServiceFaqService;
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
@RequestMapping("/api/v1/admin/service-faqs")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EDITOR')")
@Tag(name = "Admin Service FAQs", description = "Admin management endpoints for the Service page's FAQ list")
public class AdminServiceFaqController {

    private final ServiceFaqService serviceFaqService;

    @GetMapping
    @Operation(summary = "Get all FAQs for admin editing")
    public ResponseEntity<ApiResponse<List<ServiceFaqResponse>>> getFaqs() {
        List<ServiceFaqResponse> faqs = serviceFaqService.getAdminFaqs();
        return ResponseEntity.ok(ApiResponse.success("FAQs retrieved successfully", faqs));
    }

    @PutMapping
    @Operation(summary = "Save the full FAQ list (creates, updates and reorders in one call)")
    public ResponseEntity<ApiResponse<List<ServiceFaqResponse>>> saveFaqs(
            @Valid @RequestBody List<ServiceFaqUpsertRequest> faqs
    ) {
        List<ServiceFaqResponse> saved = serviceFaqService.saveFaqs(faqs);
        return ResponseEntity.ok(ApiResponse.success("FAQs saved successfully", saved));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete one FAQ immediately (soft delete, recoverable from Trash)")
    public ResponseEntity<ApiResponse<Void>> deleteFaq(@PathVariable Long id) {
        serviceFaqService.deleteFaq(id);
        return ResponseEntity.ok(ApiResponse.success("FAQ deleted successfully", null));
    }

    @PostMapping("/reset")
    @Operation(summary = "Replace the full FAQ list with the built-in defaults")
    public ResponseEntity<ApiResponse<List<ServiceFaqResponse>>> resetToDefaults() {
        List<ServiceFaqResponse> defaults = serviceFaqService.resetToDefaults();
        return ResponseEntity.ok(ApiResponse.success("FAQs reset to defaults", defaults));
    }
}
