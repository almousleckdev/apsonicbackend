package com.apsonic.backend.modules.servicefaq.mapper;

import com.apsonic.backend.modules.servicefaq.domain.ServiceFaq;
import com.apsonic.backend.modules.servicefaq.dto.ServiceFaqResponse;
import org.springframework.stereotype.Component;

@Component
public class ServiceFaqMapper {

    public ServiceFaqResponse toResponse(ServiceFaq faq) {
        if (faq == null) return null;
        return ServiceFaqResponse.builder()
                .id(String.valueOf(faq.getId()))
                .questionEn(faq.getQuestionEn())
                .questionFr(faq.getQuestionFr())
                .questionZh(faq.getQuestionZh())
                .answerEn(faq.getAnswerEn())
                .answerFr(faq.getAnswerFr())
                .answerZh(faq.getAnswerZh())
                .displayOrder(faq.getDisplayOrder())
                .build();
    }
}
