package com.apsonic.backend.modules.product.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductPerformanceCardDto {
    private Long id;
    private String imageUrl;
    private String label;
    private String labelFr;
    private String labelZh;
    private String highlight;
    private String highlightFr;
    private String highlightZh;
    private String note;
    private String noteFr;
    private String noteZh;
    private Integer displayOrder;
}
