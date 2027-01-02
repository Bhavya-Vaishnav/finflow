package com.finflow.identity.iam.dto;

import com.finflow.identity.shared.validation.ValidationRules;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResendVerificationRequest(
        @NotBlank @Email @Size(max = ValidationRules.EMAIL_MAX_LENGTH)
        String email) {
}
