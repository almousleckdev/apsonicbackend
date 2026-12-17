package com.apsonic.backend.modules.servicelocation.domain;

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
@Table(name = "service_locations", indexes = {
        @Index(name = "idx_service_locations_active", columnList = "active"),
        @Index(name = "idx_service_locations_display_order", columnList = "display_order")
})
@SQLRestriction("deleted = false")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceLocation extends BaseEntity {

    @Column(nullable = false, length = 200)
    private String name;

    /** One of "office", "dealer", "service"; validated at the request layer, not enforced in the schema. */
    @Column(nullable = false, length = 20)
    @Builder.Default
    private String type = "dealer";

    @Column(length = 200)
    private String country;

    @Column(length = 200)
    private String city;

    @Column(length = 500)
    private String address;

    @Column(length = 100)
    private String phone;

    @Column(length = 200)
    private String email;

    @Column(name = "working_hours", length = 300)
    private String workingHours;

    @Column(name = "map_embed_url", columnDefinition = "TEXT")
    private String mapEmbedUrl;

    private Double lat;
    private Double lng;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    /** Null means "use the default for this location's type": dealers/service points shown, offices hidden. */
    @Column(name = "show_on_homepage")
    private Boolean showOnHomepage;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;
}
