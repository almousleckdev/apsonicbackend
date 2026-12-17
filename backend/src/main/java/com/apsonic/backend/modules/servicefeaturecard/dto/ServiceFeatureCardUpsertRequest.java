package com.apsonic.backend.modules.servicefeaturecard.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One row of the admin's "Save" list: absent {@code id} creates a new card, a present one updates the
 * matching existing row. The array's position becomes its {@code displayOrder}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceFeatureCardUpsertRequest {

    /** Null (or blank) for a card the admin just added and hasn't persisted yet. */
    private String id;

    @NotNull(message = "Category is required")
    private Long categoryId;

    private String descriptionEn;
    private String descriptionFr;
    private String descriptionZh;
    private String ctaTextEn;
    private String ctaTextFr;
    private String ctaTextZh;
}
