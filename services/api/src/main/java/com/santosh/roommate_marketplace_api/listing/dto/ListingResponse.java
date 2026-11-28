package com.santosh.roommate_marketplace_api.listing.dto;

import com.santosh.roommate_marketplace_api.listing.entity.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

public record ListingResponse(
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
        ListingType listingType,
        LandlordApproval landlordApproval,
        String approvalNotes,
        String legalNotice,
        ListingOwnerSummary listedBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static final String LEGAL_NOTICE =
            "Cribby does not grant permission to rent or sublet. Confirm landlord approval and local requirements yourself.";

    public static ListingResponse from(Listing listing) {
        return new ListingResponse(
                listing.getId(),
                listing.getOwner().getId(),
                buildOwnerDisplayName(listing),
                listing.getTitle(),
                listing.getDescription(),
                listing.getCity(),
                listing.getNeighborhood(),
                listing.getUniversityName(),
                listing.getMonthlyRent(),
                listing.isUtilitiesIncluded(),
                listing.getSecurityDeposit(),
                listing.getEstimatedMonthlyUtilities(),
                listing.getAdditionalFees(),
                listing.getAdditionalFeesDescription(),
                listing.getPropertyType(),
                listing.getTotalBedrooms(),
                listing.getBedroomsAvailable(),
                listing.getTotalBathrooms(),
                listing.getPropertySquareFeet(),
                listing.getFurnishedStatus(),
                listing.getBathroomType(),
                listing.getRoomSquareFeet(),
                listing.getAvailableFrom(),
                listing.getMinimumLeaseMonths(),
                listing.getMaximumLeaseMonths(),
                listing.getLeaseFlexibility(),
                listing.getParkingType(),
                listing.getLaundryType(),
                Set.copyOf(listing.getAmenities()),
                listing.getPetPolicy(),
                listing.getSmokingPolicy(),
                listing.getGuestPolicy(),
                listing.getRoomType(),
                listing.getGenderPreference(),
                listing.getStatus(),
                listing.getListingType(),
                listing.getLandlordApproval(),
                listing.getApprovalNotes(),
                LEGAL_NOTICE,
                ListingOwnerSummary.from(listing.getOwner()),
                listing.getCreatedAt(),
                listing.getUpdatedAt()
        );
    }

    private static String buildOwnerDisplayName(Listing listing) {
        String firstName = listing.getOwner().getFirstName();
        String lastName = listing.getOwner().getLastName();

        if (firstName == null || firstName.isBlank()) {
            return null;
        }
        if (lastName == null || lastName.isBlank()) {
            return firstName;
        }
        return firstName + " " + lastName.substring(0, 1) + ".";
    }
}
