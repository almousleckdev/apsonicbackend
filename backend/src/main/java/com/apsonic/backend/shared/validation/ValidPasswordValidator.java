package com.apsonic.backend.shared.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

public class ValidPasswordValidator implements ConstraintValidator<ValidPassword, String> {

    // Minimum 8 chars, at least 1 digit, 1 lower, 1 upper, 1 special char
    private static final Pattern PASSWORD_PATTERN = Pattern.compile(
            "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!._\\-])(?=\\S+$).{8,}$"
    );

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        // Null/blank is left to @NotBlank where the field is required; here it just means "not provided",
        // which lets this constraint also guard optional password fields (e.g. admin-set passwords).
        if (password == null || password.isBlank()) {
            return true;
        }
        return PASSWORD_PATTERN.matcher(password).matches();
    }
}
