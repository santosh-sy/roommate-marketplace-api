package com.santosh.roommate_marketplace_api.property.dto;

import com.santosh.roommate_marketplace_api.property.entity.PropertyStatus;
import jakarta.validation.constraints.NotNull;

public record PropertyStatusRequest(@NotNull PropertyStatus status) {
}
