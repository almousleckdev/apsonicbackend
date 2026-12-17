package com.apsonic.backend.modules.servicefaq.domain;

import com.apsonic.backend.shared.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "service_faqs", indexes = {
        @Index(name = "idx_service_faqs_display_order", columnList = "display_order")
})
@SQLRestriction("deleted = false")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceFaq extends BaseEntity {

    @Column(name = "question_en", nullable = false, length = 500)
    private String questionEn;

    @Column(name = "question_fr", length = 500)
    private String questionFr;

    @Column(name = "question_zh", length = 500)
    private String questionZh;

    @Column(name = "answer_en", nullable = false, columnDefinition = "TEXT")
    private String answerEn;

    @Column(name = "answer_fr", columnDefinition = "TEXT")
    private String answerFr;

    @Column(name = "answer_zh", columnDefinition = "TEXT")
    private String answerZh;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;
}
