package com.apsonic.backend.modules.servicefaq.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One row of the admin's "Save" list: absent {@code id} creates a new FAQ, a present one updates the
 * matching existing row. The array's position becomes its {@code displayOrder}. Text fields are left
 * optional at this layer (not {@code @NotBlank}) so a freshly-added, not-yet-filled-in FAQ still saves,
 * matching the old blob's behavior; the service defaults a blank question/answer to an empty string.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceFaqUpsertRequest {

    /** Null (or blank) for an FAQ the admin just added and hasn't persisted yet. */
    private String id;

    private String questionEn;
    private String questionFr;
    private String questionZh;
    private String answerEn;
    private String answerFr;
    private String answerZh;
}
