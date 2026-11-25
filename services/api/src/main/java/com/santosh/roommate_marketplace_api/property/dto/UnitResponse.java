package com.santosh.roommate_marketplace_api.property.dto;

import com.santosh.roommate_marketplace_api.property.entity.Unit;
import com.santosh.roommate_marketplace_api.property.entity.UnitStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record UnitResponse(
        Long id,
        Long propertyId,
        String label,
        UnitStatus status,
        Integer bedrooms,
        BigDecimal bathrooms,
        BigDecimal monthlyRent,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static UnitResponse from(Unit unit) {
        return new UnitResponse(unit.getId(), unit.getProperty().getId(), unit.getLabel(), unit.getStatus(),
                unit.getBedrooms(), unit.getBathrooms(), unit.getMonthlyRent(),
                unit.getCreatedAt(), unit.getUpdatedAt());
    }
}
