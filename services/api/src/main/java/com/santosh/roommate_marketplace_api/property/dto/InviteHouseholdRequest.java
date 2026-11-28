package com.santosh.roommate_marketplace_api.property.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record InviteHouseholdRequest(
        @NotNull Long householdId,
        LocalDate moveInDate
) {
}
