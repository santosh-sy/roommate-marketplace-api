package com.santosh.roommate_marketplace_api.property.dto;

import com.santosh.roommate_marketplace_api.listing.entity.PropertyType;
import com.santosh.roommate_marketplace_api.property.entity.Property;
import com.santosh.roommate_marketplace_api.property.entity.PropertyStatus;

import java.time.LocalDateTime;

public record PropertyResponse(
        Long id,
        String name,
        String addressLine1,
        String city,
        String state,
        String postalCode,
        PropertyType propertyType,
        String description,
        PropertyStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static PropertyResponse from(Property property) {
        return new PropertyResponse(property.getId(), property.getName(), property.getAddressLine1(),
                property.getCity(), property.getState(), property.getPostalCode(), property.getPropertyType(),
                property.getDescription(), property.getStatus(), property.getCreatedAt(), property.getUpdatedAt());
    }
}
