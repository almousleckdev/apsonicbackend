package com.apsonic.backend.modules.servicefaq.controller;

import com.apsonic.backend.modules.servicefaq.dto.ServiceFaqResponse;
import com.apsonic.backend.modules.servicefaq.service.ServiceFaqService;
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
@RequestMapping("/api/v1/service-faqs")
@RequiredArgsConstructor
@Tag(name = "Service FAQs", description = "Public endpoint for the Service page's FAQ list")
public class ServiceFaqController {

    private final ServiceFaqService serviceFaqService;

    @GetMapping
    @Operation(summary = "Get all FAQs")
    public ResponseEntity<ApiResponse<List<ServiceFaqResponse>>> getFaqs() {
        List<ServiceFaqResponse> faqs = serviceFaqService.getPublicFaqs();
        return ResponseEntity.ok(ApiResponse.success("FAQs retrieved successfully", faqs));
    }
}
