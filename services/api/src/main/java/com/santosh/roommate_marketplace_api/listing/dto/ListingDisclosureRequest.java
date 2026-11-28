package com.santosh.roommate_marketplace_api.listing.dto;

import com.santosh.roommate_marketplace_api.listing.entity.LandlordApproval;
import com.santosh.roommate_marketplace_api.listing.entity.ListingType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Declares whether a listing is a room or a sublease, and its landlord-approval status. */
public record ListingDisclosureRequest(
        @NotNull ListingType listingType,
        @NotNull LandlordApproval landlordApproval,
        @Size(max = 500) String approvalNotes,
        Long householdId,
        Long unitId
) {
}
