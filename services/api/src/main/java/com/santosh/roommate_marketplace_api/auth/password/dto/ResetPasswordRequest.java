package com.santosh.roommate_marketplace_api.auth.password.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank
        @Size(max = 512)
        String token,

        @NotBlank
        @Size(min = 12, max = 72)
        String newPassword
) {
    @Override
    public String toString() {
        return "ResetPasswordRequest[token=[REDACTED], newPassword=[REDACTED]]";
    }
}
