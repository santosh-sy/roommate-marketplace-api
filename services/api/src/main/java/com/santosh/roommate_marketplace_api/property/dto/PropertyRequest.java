package com.santosh.roommate_marketplace_api.property.dto;

import com.santosh.roommate_marketplace_api.listing.entity.PropertyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PropertyRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 200) String addressLine1,
        @NotBlank @Size(max = 120) String city,
        @NotBlank @Size(max = 60) String state,
        @NotBlank @Size(max = 20) String postalCode,
        @NotNull PropertyType propertyType,
        @Size(max = 3000) String description
) {}
