package com.santosh.roommate_marketplace_api.listing.dto;

import com.santosh.roommate_marketplace_api.listing.entity.*;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

public record ListingRequest(
        @NotBlank
        @Size(max = 160)
        String title,

        @NotBlank
        @Size(max = 3000)
        String description,

        @NotBlank
        @Size(max = 120)
        String city,

        @Size(max = 120)
        String neighborhood,

        @Size(max = 160)
        String universityName,

        @NotNull
        @DecimalMin(value = "0.01")
        BigDecimal monthlyRent,

        boolean utilitiesIncluded,

        @DecimalMin(value = "0.00") @Digits(integer = 8, fraction = 2)
        BigDecimal securityDeposit,

        @DecimalMin(value = "0.00") @Digits(integer = 8, fraction = 2)
        BigDecimal estimatedMonthlyUtilities,

        @DecimalMin(value = "0.00") @Digits(integer = 8, fraction = 2)
        BigDecimal additionalFees,

        @Size(max = 1000)
        String additionalFeesDescription,

        PropertyType propertyType,

        @Min(0) @Max(100)
        Integer totalBedrooms,

        @Min(0) @Max(100)
        Integer bedroomsAvailable,

        @DecimalMin(value = "0.5") @Digits(integer = 2, fraction = 1)
        BigDecimal totalBathrooms,

        @Min(1) @Max(100000)
        Integer propertySquareFeet,

        FurnishedStatus furnishedStatus,

        BathroomType bathroomType,

        @Min(1) @Max(10000)
        Integer roomSquareFeet,

        LocalDate availableFrom,

        @Min(1) @Max(120)
        Integer minimumLeaseMonths,

        @Min(1) @Max(120)
        Integer maximumLeaseMonths,

        LeaseFlexibility leaseFlexibility,

        ParkingType parkingType,

        LaundryType laundryType,

        @Size(max = 20)
        Set<Amenity> amenities,

        PetPolicy petPolicy,

        SmokingPolicy smokingPolicy,

        GuestPolicy guestPolicy,

        @NotNull
        RoomType roomType,

        @NotNull
        GenderPreference genderPreference,

        @Size(max = 500)
        String exactAddress,

        Boolean replaceEnhancedFields
) {
    public ListingRequest(
            String title, String description, String city, String neighborhood,
            String universityName, BigDecimal monthlyRent, boolean utilitiesIncluded,
            LocalDate availableFrom, RoomType roomType,
            GenderPreference genderPreference, String exactAddress
    ) {
        this(title, description, city, neighborhood, universityName, monthlyRent,
                utilitiesIncluded, null, null, null, null, null, null, null,
                null, null, null, null, null, availableFrom, null, null, null, null,
                null, null, null, null, null, roomType, genderPreference,
                exactAddress, null);
    }

    @AssertTrue(message = "bedroomsAvailable must not exceed totalBedrooms")
    public boolean isBedroomCountValid() {
        return totalBedrooms == null || bedroomsAvailable == null
                || bedroomsAvailable <= totalBedrooms;
    }

    @AssertTrue(message = "maximumLeaseMonths must be at least minimumLeaseMonths")
    public boolean isLeaseRangeValid() {
        return minimumLeaseMonths == null || maximumLeaseMonths == null
                || maximumLeaseMonths >= minimumLeaseMonths;
    }

    @AssertTrue(message = "totalBathrooms must use whole or half-bath increments")
    public boolean isBathroomIncrementValid() {
        return totalBathrooms == null
                || totalBathrooms.remainder(new BigDecimal("0.5")).compareTo(BigDecimal.ZERO) == 0;
    }
}
