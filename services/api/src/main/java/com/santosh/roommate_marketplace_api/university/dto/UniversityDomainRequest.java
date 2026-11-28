package com.santosh.roommate_marketplace_api.university.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UniversityDomainRequest(
        @NotBlank
        @Size(max = 255)
        String domain,

        @NotBlank
        @Size(max = 160)
        String universityName
) {
}
