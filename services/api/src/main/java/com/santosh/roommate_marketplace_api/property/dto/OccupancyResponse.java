package com.santosh.roommate_marketplace_api.property.dto;

import com.santosh.roommate_marketplace_api.property.entity.Occupancy;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyInitiator;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record OccupancyResponse(
        Long id,
        OccupancyStatus status,
        OccupancyInitiator initiatedBy,
        Long unitId,
        String unitLabel,
        Long propertyId,
        String propertyName,
        String propertyAddress,
        Long householdId,
        String householdName,
        LocalDate moveInDate,
        LocalDate moveOutDate,
        LocalDateTime createdAt,
        LocalDateTime decidedAt,
        List<OccupantResponse> members
) {
    public static OccupancyResponse from(Occupancy o, List<OccupantResponse> members) {
        var unit = o.getUnit();
        var property = unit.getProperty();
        String address = property.getAddressLine1() + ", " + property.getCity() + ", "
                + property.getState() + " " + property.getPostalCode();
        return new OccupancyResponse(
                o.getId(),
                o.getStatus(),
                o.getInitiatedBy(),
                unit.getId(),
                unit.getUnitLabel(),
                property.getId(),
                property.getName(),
                address,
                o.getHousehold().getId(),
                o.getHousehold().getName(),
                o.getMoveInDate(),
                o.getMoveOutDate(),
                o.getCreatedAt(),
                o.getDecidedAt(),
                members
        );
    }
}
