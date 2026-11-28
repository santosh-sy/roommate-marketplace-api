package com.santosh.roommate_marketplace_api.property.dto;

import com.santosh.roommate_marketplace_api.property.entity.UnitStatus;
import jakarta.validation.constraints.NotNull;

public record UnitStatusRequest(@NotNull UnitStatus status) {
}
