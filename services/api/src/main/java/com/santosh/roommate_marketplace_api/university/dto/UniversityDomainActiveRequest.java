package com.santosh.roommate_marketplace_api.university.dto;

import jakarta.validation.constraints.NotNull;

public record UniversityDomainActiveRequest(
        @NotNull
        Boolean active
) {
}
