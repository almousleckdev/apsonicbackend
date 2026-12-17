package com.apsonic.backend.modules.servicefaq.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceFaqResponse {
    private String id;
    private String questionEn;
    private String questionFr;
    private String questionZh;
    private String answerEn;
    private String answerFr;
    private String answerZh;
    private Integer displayOrder;
}
