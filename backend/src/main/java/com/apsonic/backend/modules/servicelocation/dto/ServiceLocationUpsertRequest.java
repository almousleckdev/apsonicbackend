package com.apsonic.backend.modules.servicelocation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One row of the admin's "Save" list: absent {@code id} creates a new location, a present one updates the
 * matching existing row. The array's position becomes its {@code displayOrder}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceLocationUpsertRequest {

    /** Null (or blank) for a location the admin just added and hasn't persisted yet. */
    private String id;

    @NotBlank(message = "Name is required")
    @Size(max = 200, message = "Name must be at most 200 characters")
    private String name;

    @Builder.Default
    @Pattern(regexp = "office|dealer|service", message = "Type must be office, dealer or service")
    private String type = "dealer";

    @Size(max = 200, message = "Country must be at most 200 characters")
    private String country;
    @Size(max = 200, message = "City must be at most 200 characters")
    private String city;
    @Size(max = 500, message = "Address must be at most 500 characters")
    private String address;
    @Size(max = 100, message = "Phone must be at most 100 characters")
    private String phone;
    @Size(max = 200, message = "Email must be at most 200 characters")
    private String email;
    @Size(max = 300, message = "Working hours must be at most 300 characters")
    private String workingHours;
    @Size(max = 4000, message = "Map embed URL is too long")
    private String mapEmbedUrl;

    private Double lat;
    private Double lng;

    @Builder.Default
    private Boolean active = true;

    /** Null means "use the default for this location's type". */
    private Boolean showOnHomepage;
}
