package com.santosh.roommate_marketplace_api.listing.service;

import com.santosh.roommate_marketplace_api.audit.AuditService;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.listing.dto.ListingDisclosureRequest;
import com.santosh.roommate_marketplace_api.listing.dto.OwnerListingResponse;
import com.santosh.roommate_marketplace_api.listing.entity.LandlordApproval;
import com.santosh.roommate_marketplace_api.listing.entity.Listing;
import com.santosh.roommate_marketplace_api.listing.entity.ListingType;
import com.santosh.roommate_marketplace_api.listing.repository.ListingRepository;
import com.santosh.roommate_marketplace_api.property.entity.Occupancy;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyStatus;
import com.santosh.roommate_marketplace_api.property.repository.OccupancyRepository;
import com.santosh.roommate_marketplace_api.roommategroup.repository.GroupMembershipRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Records what a lister says about landlord approval and which household/unit the listing relates to.
 * Cribby stores the disclosure; it never grants or verifies permission to sublet.
 */
@Service
public class ListingDisclosureService {

    private final ListingRepository listings;
    private final UserRepository users;
    private final GroupMembershipRepository memberships;
    private final OccupancyRepository occupancies;
    private final AuditService audit;

    public ListingDisclosureService(
            ListingRepository listings,
            UserRepository users,
            GroupMembershipRepository memberships,
            OccupancyRepository occupancies,
            AuditService audit
    ) {
        this.listings = listings;
        this.users = users;
        this.memberships = memberships;
        this.occupancies = occupancies;
        this.audit = audit;
    }

    @Transactional
    public OwnerListingResponse update(Long listingId, String ownerEmail, ListingDisclosureRequest request) {
        User user = users.findByEmailIgnoreCase(ownerEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        Listing listing = listings.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
        if (!listing.getOwner().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the listing owner can modify this listing");
        }

        if (request.listingType() == ListingType.SUBLEASE
                && request.landlordApproval() == LandlordApproval.NOT_DISCLOSED) {
            throw new BadRequestException("A sublease must disclose its landlord approval status");
        }
        if (request.unitId() != null && request.householdId() == null) {
            throw new BadRequestException("householdId is required when unitId is set");
        }
        if (request.householdId() != null) {
            if (!memberships.existsByGroupIdAndUserId(request.householdId(), user.getId())) {
                throw new AccessDeniedException("You are not a member of that household");
            }
            if (request.unitId() != null) {
                List<Occupancy> active = occupancies.findByUnitIdAndStatus(request.unitId(), OccupancyStatus.ACTIVE);
                boolean linked = active.stream()
                        .anyMatch(o -> o.getHousehold().getId().equals(request.householdId()));
                if (!linked) {
                    throw new BadRequestException("That household has no active occupancy for this unit");
                }
            }
        }

        listing.setListingType(request.listingType());
        listing.setLandlordApproval(request.landlordApproval());
        String notes = request.approvalNotes() == null || request.approvalNotes().isBlank()
                ? null : request.approvalNotes().trim();
        listing.setApprovalNotes(notes);
        listing.setHouseholdId(request.householdId());
        listing.setUnitId(request.unitId());
        Listing saved = listings.save(listing);

        audit.record(user.getId(), "LISTING_DISCLOSURE_UPDATED", "Listing", saved.getId(),
                "type=" + saved.getListingType() + ", approval=" + saved.getLandlordApproval());
        return OwnerListingResponse.from(saved);
    }
}
