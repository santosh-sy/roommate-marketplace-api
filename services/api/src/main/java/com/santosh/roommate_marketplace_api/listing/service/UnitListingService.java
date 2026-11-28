package com.santosh.roommate_marketplace_api.listing.service;

import com.santosh.roommate_marketplace_api.audit.AuditService;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ConflictException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.listing.dto.OwnerListingResponse;
import com.santosh.roommate_marketplace_api.listing.entity.Listing;
import com.santosh.roommate_marketplace_api.listing.entity.ListingStatus;
import com.santosh.roommate_marketplace_api.listing.entity.RoomType;
import com.santosh.roommate_marketplace_api.listing.repository.ListingRepository;
import com.santosh.roommate_marketplace_api.property.entity.Property;
import com.santosh.roommate_marketplace_api.property.entity.Unit;
import com.santosh.roommate_marketplace_api.property.entity.UnitStatus;
import com.santosh.roommate_marketplace_api.property.repository.UnitRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Lets a landlord publish a vacant unit as a public listing, prefilled from the property and unit. */
@Service
public class UnitListingService {

    private final UnitRepository units;
    private final UserRepository users;
    private final ListingRepository listings;
    private final AuditService audit;

    public UnitListingService(UnitRepository units, UserRepository users, ListingRepository listings, AuditService audit) {
        this.units = units;
        this.users = users;
        this.listings = listings;
        this.audit = audit;
    }

    @Transactional
    public OwnerListingResponse publish(String landlordEmail, Long unitId) {
        User landlord = users.findByEmailIgnoreCase(landlordEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        Unit unit = units.findByIdAndPropertyLandlordId(unitId, landlord.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found"));
        if (unit.getStatus() != UnitStatus.VACANT) {
            throw new BadRequestException("Only vacant units can be published");
        }
        if (unit.getMonthlyRent() == null || unit.getMonthlyRent().signum() <= 0) {
            throw new BadRequestException("Set a monthly rent on the unit before publishing");
        }
        var existing = listings.findFirstByUnitIdOrderByIdDesc(unitId);
        if (existing.isPresent()) {
            Listing current = existing.get();
            if (current.getStatus() == ListingStatus.AVAILABLE) {
                throw new ConflictException("This unit already has an active listing");
            }
            // Re-publish the previous listing so earlier edits, photos and conversations are kept.
            current.setStatus(ListingStatus.AVAILABLE);
            audit.record(landlord.getId(), "UNIT_LISTING_REPUBLISHED", "LISTING", current.getId(), "unit " + unitId);
            return OwnerListingResponse.from(listings.save(current));
        }

        Property property = unit.getProperty();
        Listing listing = new Listing();
        listing.setOwner(landlord);
        listing.setTitle(truncate(property.getName() + " — " + unit.getUnitLabel(), 160));
        String description = firstNonBlank(unit.getDescription(), property.getDescription(),
                unit.getUnitLabel() + " at " + property.getName() + ".");
        listing.setDescription(truncate(description, 3000));
        String state = property.getState() == null ? "" : property.getState().trim();
        listing.setCity(truncate(state.isEmpty() ? property.getCity() : property.getCity() + ", " + state, 120));
        listing.setMonthlyRent(unit.getMonthlyRent());
        listing.setUtilitiesIncluded(false);
        listing.setTotalBedrooms(unit.getBedrooms());
        listing.setTotalBathrooms(unit.getBathrooms());
        listing.setRoomType(unit.getBedrooms() != null && unit.getBedrooms() == 0 ? RoomType.STUDIO : RoomType.OTHER);
        listing.setExactAddress(truncate(property.getAddressLine1(), 255));
        listing.setUnitId(unitId);
        listing.setStatus(ListingStatus.AVAILABLE);
        Listing saved = listings.save(listing);
        audit.record(landlord.getId(), "UNIT_LISTING_PUBLISHED", "LISTING", saved.getId(), "unit " + unitId);
        return OwnerListingResponse.from(saved);
    }

    @Transactional
    public OwnerListingResponse unpublish(String landlordEmail, Long unitId) {
        User landlord = users.findByEmailIgnoreCase(landlordEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        units.findByIdAndPropertyLandlordId(unitId, landlord.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found"));
        Listing listing = listings.findFirstByUnitIdOrderByIdDesc(unitId)
                .filter(found -> found.getStatus() == ListingStatus.AVAILABLE)
                .orElseThrow(() -> new ResourceNotFoundException("This unit has no published listing"));
        listing.setStatus(ListingStatus.PENDING);
        audit.record(landlord.getId(), "UNIT_LISTING_UNPUBLISHED", "LISTING", listing.getId(), "unit " + unitId);
        return OwnerListingResponse.from(listings.save(listing));
    }

    /** Listings this landlord created from units: unit id, listing id and status. */
    @Transactional(readOnly = true)
    public List<UnitListingSummary> summaries(String landlordEmail) {
        return listings.findByOwnerEmailIgnoreCaseAndUnitIdIsNotNull(landlordEmail).stream()
                .map(l -> new UnitListingSummary(l.getUnitId(), l.getId(), l.getStatus()))
                .toList();
    }

    public record UnitListingSummary(Long unitId, Long listingId, ListingStatus status) { }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value.trim();
        }
        return "";
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}
