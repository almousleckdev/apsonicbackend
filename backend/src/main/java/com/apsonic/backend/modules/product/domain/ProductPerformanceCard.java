package com.apsonic.backend.modules.product.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "product_performance_cards")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductPerformanceCard {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    @JsonIgnore
    private Product product;

    @Column(name = "image_url", nullable = false, columnDefinition = "TEXT")
    private String imageUrl;

    @Column(length = 100)
    private String label;

    @Column(name = "label_fr", length = 100)
    private String labelFr;

    @Column(name = "label_zh", length = 100)
    private String labelZh;

    @Column(length = 100)
    private String highlight;

    @Column(name = "highlight_fr", length = 100)
    private String highlightFr;

    @Column(name = "highlight_zh", length = 100)
    private String highlightZh;

    @Column(length = 200)
    private String note;

    @Column(name = "note_fr", length = 200)
    private String noteFr;

    @Column(name = "note_zh", length = 200)
    private String noteZh;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;
}
