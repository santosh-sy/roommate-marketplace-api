package com.santosh.roommate_marketplace_api.property.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OccupancyRequestRequest(
        @NotNull Long householdId,
        @NotBlank @Size(max = 20) String unitCode
) {
}
