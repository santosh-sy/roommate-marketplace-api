package com.santosh.roommate_marketplace_api.property.dto;

import com.santosh.roommate_marketplace_api.property.entity.Unit;
import com.santosh.roommate_marketplace_api.property.entity.UnitStatus;

import java.math.BigDecimal;

public record UnitResponse(
        Long id,
        Long propertyId,
        String unitLabel,
        Integer bedrooms,
        BigDecimal bathrooms,
        BigDecimal monthlyRent,
        String description,
        UnitStatus status,
        String joinCode
) {
    /** Landlord view: includes the join code. */
    public static UnitResponse from(Unit u) {
        return new UnitResponse(
                u.getId(),
                u.getProperty().getId(),
                u.getUnitLabel(),
                u.getBedrooms(),
                u.getBathrooms(),
                u.getMonthlyRent(),
                u.getDescription(),
                u.getStatus(),
                u.getJoinCode()
        );
    }
}
