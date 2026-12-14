package com.apsonic.backend.modules.auth.dto.request;

import com.apsonic.backend.shared.validation.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateUserRequest {

    @NotBlank(message = "Username is required")
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    /** Optional. Without one the person receives an email invitation to choose their own password. */
    @ValidPassword
    private String password;

    private String firstName;
    private String lastName;
    private String avatarUrl;

    @Builder.Default
    private Boolean enabled = true;

    @NotEmpty(message = "At least one role is required")
    private List<String> roles;
}
