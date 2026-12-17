package com.apsonic.backend.modules.servicelocation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceLocationResponse {
    private String id;
    private String name;
    private String type;
    private String country;
    private String city;
    private String address;
    private String phone;
    private String email;
    private String workingHours;
    private String mapEmbedUrl;
    private Double lat;
    private Double lng;
    private Boolean active;
    private Boolean showOnHomepage;
    private Integer displayOrder;
}
