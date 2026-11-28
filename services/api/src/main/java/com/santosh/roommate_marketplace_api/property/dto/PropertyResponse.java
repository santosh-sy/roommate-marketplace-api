package com.santosh.roommate_marketplace_api.property.dto;

import com.santosh.roommate_marketplace_api.listing.entity.PropertyType;
import com.santosh.roommate_marketplace_api.property.entity.Property;
import com.santosh.roommate_marketplace_api.property.entity.PropertyStatus;

import java.time.LocalDateTime;

public record PropertyResponse(
        Long id,
        String name,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String postalCode,
        PropertyType propertyType,
        String description,
        PropertyStatus status,
        long unitCount,
        LocalDateTime createdAt
) {
    public static PropertyResponse from(Property p, long unitCount) {
        return new PropertyResponse(
                p.getId(),
                p.getName(),
                p.getAddressLine1(),
                p.getAddressLine2(),
                p.getCity(),
                p.getState(),
                p.getPostalCode(),
                p.getPropertyType(),
                p.getDescription(),
                p.getStatus(),
                unitCount,
                p.getCreatedAt()
        );
    }
}
