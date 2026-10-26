package com.santosh.roommate_marketplace_api.listing.dto;

import com.santosh.roommate_marketplace_api.listing.entity.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

public record OwnerListingResponse(
        Long id,
        Long ownerId,
        String ownerDisplayName,
        String title,
        String description,
        String city,
        String neighborhood,
        String universityName,
        BigDecimal monthlyRent,
        boolean utilitiesIncluded,
        BigDecimal securityDeposit,
        BigDecimal estimatedMonthlyUtilities,
        BigDecimal additionalFees,
        String additionalFeesDescription,
        PropertyType propertyType,
        Integer totalBedrooms,
        Integer bedroomsAvailable,
        BigDecimal totalBathrooms,
        Integer propertySquareFeet,
        FurnishedStatus furnishedStatus,
        BathroomType bathroomType,
        Integer roomSquareFeet,
        LocalDate availableFrom,
        Integer minimumLeaseMonths,
        Integer maximumLeaseMonths,
        LeaseFlexibility leaseFlexibility,
        ParkingType parkingType,
        LaundryType laundryType,
        Set<Amenity> amenities,
        PetPolicy petPolicy,
        SmokingPolicy smokingPolicy,
        GuestPolicy guestPolicy,
        RoomType roomType,
        GenderPreference genderPreference,
        ListingStatus status,
        ListingOwnerSummary listedBy,
        String exactAddress,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static OwnerListingResponse from(Listing listing) {
        ListingResponse publicResponse = ListingResponse.from(listing);
        return new OwnerListingResponse(
                publicResponse.id(),
                publicResponse.ownerId(),
                publicResponse.ownerDisplayName(),
                publicResponse.title(),
                publicResponse.description(),
                publicResponse.city(),
                publicResponse.neighborhood(),
                publicResponse.universityName(),
                publicResponse.monthlyRent(),
                publicResponse.utilitiesIncluded(),
                publicResponse.securityDeposit(),
                publicResponse.estimatedMonthlyUtilities(),
                publicResponse.additionalFees(),
                publicResponse.additionalFeesDescription(),
                publicResponse.propertyType(),
                publicResponse.totalBedrooms(),
                publicResponse.bedroomsAvailable(),
                publicResponse.totalBathrooms(),
                publicResponse.propertySquareFeet(),
                publicResponse.furnishedStatus(),
                publicResponse.bathroomType(),
                publicResponse.roomSquareFeet(),
                publicResponse.availableFrom(),
                publicResponse.minimumLeaseMonths(),
                publicResponse.maximumLeaseMonths(),
                publicResponse.leaseFlexibility(),
                publicResponse.parkingType(),
                publicResponse.laundryType(),
                publicResponse.amenities(),
                publicResponse.petPolicy(),
                publicResponse.smokingPolicy(),
                publicResponse.guestPolicy(),
                publicResponse.roomType(),
                publicResponse.genderPreference(),
                publicResponse.status(),
                publicResponse.listedBy(),
                listing.getExactAddress(),
                publicResponse.createdAt(),
                publicResponse.updatedAt()
        );
    }
}
