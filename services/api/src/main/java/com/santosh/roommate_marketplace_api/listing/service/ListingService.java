package com.santosh.roommate_marketplace_api.listing.service;

import com.santosh.roommate_marketplace_api.common.dto.PagedResponse;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ConflictException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.favorite.repository.FavoriteRepository;
import com.santosh.roommate_marketplace_api.listing.dto.ListingRequest;
import com.santosh.roommate_marketplace_api.listing.dto.ListingResponse;
import com.santosh.roommate_marketplace_api.listing.dto.ListingSearchCriteria;
import com.santosh.roommate_marketplace_api.listing.dto.OwnerListingResponse;
import com.santosh.roommate_marketplace_api.listing.entity.Listing;
import com.santosh.roommate_marketplace_api.listing.entity.ListingStatus;
import com.santosh.roommate_marketplace_api.listing.repository.ListingRepository;
import com.santosh.roommate_marketplace_api.listing.repository.ListingSpecifications;
import com.santosh.roommate_marketplace_api.message.repository.ConversationRepository;
import com.santosh.roommate_marketplace_api.report.repository.ReportRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.entity.UserType;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.List;
import java.util.Set;

@Service
public class ListingService {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt",
            "updatedAt",
            "monthlyRent",
            "availableFrom",
            "title",
            "city"
    );

    private final ListingRepository listingRepository;
    private final UserRepository userRepository;
    private final FavoriteRepository favoriteRepository;
    private final ConversationRepository conversationRepository;
    private final ReportRepository reportRepository;

    public ListingService(
            ListingRepository listingRepository,
            UserRepository userRepository,
            FavoriteRepository favoriteRepository,
            ConversationRepository conversationRepository,
            ReportRepository reportRepository
    ) {
        this.listingRepository = listingRepository;
        this.userRepository = userRepository;
        this.favoriteRepository = favoriteRepository;
        this.conversationRepository = conversationRepository;
        this.reportRepository = reportRepository;
    }

    @Transactional
    public OwnerListingResponse createListing(String ownerEmail, ListingRequest request) {
        User owner = getUserByEmail(ownerEmail);
        requireLandlord(owner);

        Listing listing = new Listing();
        listing.setOwner(owner);
        applyRequest(listing, request, false);
        listing.setStatus(ListingStatus.AVAILABLE);

        return OwnerListingResponse.from(listingRepository.save(listing));
    }

    @Transactional(readOnly = true)
    public Long getUserIdByEmail(String email) {
        return getUserByEmail(email).getId();
    }

    @Transactional(readOnly = true)
    public PagedResponse<ListingResponse> searchAvailableListings(
            ListingSearchCriteria criteria,
            Integer page,
            Integer size,
            String sort
    ) {
        Pageable pageable = buildPageable(page, size, sort);
        Page<ListingResponse> listings = listingRepository
                .findAll(ListingSpecifications.publicSearch(criteria), pageable)
                .map(ListingResponse::from);
        return PagedResponse.from(listings);
    }

    @Transactional(readOnly = true)
    public ListingResponse getPublicListing(Long id) {
        Listing listing = listingRepository.findById(id)
                .filter(foundListing -> foundListing.getStatus() == ListingStatus.AVAILABLE)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));

        return ListingResponse.from(listing);
    }

    @Transactional(readOnly = true)
    public List<OwnerListingResponse> getMyListings(String ownerEmail) {
        requireLandlord(getUserByEmail(ownerEmail));
        return listingRepository.findByOwnerEmailIgnoreCaseOrderByCreatedAtDesc(ownerEmail)
                .stream()
                .map(OwnerListingResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OwnerListingResponse getMyListing(Long id, String ownerEmail) {
        return OwnerListingResponse.from(getListingForOwner(id, ownerEmail));
    }

    @Transactional
    public OwnerListingResponse updateListing(Long id, String ownerEmail, ListingRequest request) {
        Listing listing = getListingForOwner(id, ownerEmail);
        applyRequest(listing, request, true);
        return OwnerListingResponse.from(listing);
    }

    @Transactional
    public void deleteListing(Long id, String ownerEmail) {
        Listing listing = getListingForOwner(id, ownerEmail);
        if (conversationRepository.existsByListingId(id)) {
            throw new ConflictException("Listing cannot be deleted while conversations exist");
        }
        if (reportRepository.existsByReportedListingId(id)) {
            throw new ConflictException("Listing cannot be deleted while reports exist");
        }

        try {
            favoriteRepository.deleteAllByListingId(id);
            favoriteRepository.flush();
            listingRepository.delete(listing);
            listingRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            if (isForeignKeyViolation(ex)) {
                throw new ConflictException("Listing cannot be deleted because related records exist");
            }
            throw ex;
        }
    }

    @Transactional
    public OwnerListingResponse updateStatus(Long id, String ownerEmail, ListingStatus status) {
        Listing listing = getListingForOwner(id, ownerEmail);
        listing.setStatus(status);
        return OwnerListingResponse.from(listing);
    }

    private Listing getListingForOwner(Long id, String ownerEmail) {
        Listing listing = listingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));

        requireLandlord(listing.getOwner());

        if (!listing.getOwner().getEmail().equalsIgnoreCase(ownerEmail)) {
            throw new AccessDeniedException("Only the listing owner can modify this listing");
        }

        return listing;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

    private void requireLandlord(User user) {
        if (user.getUserType() != UserType.LANDLORD) {
            throw new AccessDeniedException("Landlord account required");
        }
    }

    private Pageable buildPageable(Integer page, Integer size, String sort) {
        int pageNumber = page == null ? 0 : page;
        int pageSize = size == null ? DEFAULT_PAGE_SIZE : size;

        if (pageNumber < 0) {
            throw new BadRequestException("Page must be greater than or equal to 0");
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new BadRequestException("Size must be between 1 and 50");
        }

        return PageRequest.of(pageNumber, pageSize, parseSort(sort));
    }

    private Sort parseSort(String sort) {
        String sortValue = sort == null || sort.isBlank() ? "createdAt,desc" : sort.trim();
        String[] parts = sortValue.split(",");
        String field = parts[0].trim();
        String directionValue = parts.length > 1 ? parts[1].trim() : "asc";

        if (!ALLOWED_SORT_FIELDS.contains(field)) {
            throw new BadRequestException("Unsupported sort field: " + field);
        }

        Sort.Direction direction;
        try {
            direction = Sort.Direction.fromString(directionValue);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unsupported sort direction: " + directionValue);
        }

        return Sort.by(direction, field);
    }

    private void applyRequest(Listing listing, ListingRequest request, boolean preserveLegacyEnhancedFields) {
        listing.setTitle(request.title().trim());
        listing.setDescription(request.description().trim());
        listing.setCity(request.city().trim());
        listing.setNeighborhood(trimToNull(request.neighborhood()));
        listing.setUniversityName(trimToNull(request.universityName()));
        listing.setMonthlyRent(request.monthlyRent());
        listing.setUtilitiesIncluded(request.utilitiesIncluded());
        listing.setAvailableFrom(request.availableFrom());
        if (!preserveLegacyEnhancedFields || shouldReplaceEnhancedFields(request)) {
            listing.setSecurityDeposit(request.securityDeposit());
            listing.setEstimatedMonthlyUtilities(request.estimatedMonthlyUtilities());
            listing.setAdditionalFees(request.additionalFees());
            listing.setAdditionalFeesDescription(trimToNull(request.additionalFeesDescription()));
            listing.setPropertyType(request.propertyType());
            listing.setTotalBedrooms(request.totalBedrooms());
            listing.setBedroomsAvailable(request.bedroomsAvailable());
            listing.setTotalBathrooms(request.totalBathrooms());
            listing.setPropertySquareFeet(request.propertySquareFeet());
            listing.setFurnishedStatus(request.furnishedStatus());
            listing.setBathroomType(request.bathroomType());
            listing.setRoomSquareFeet(request.roomSquareFeet());
            listing.setMinimumLeaseMonths(request.minimumLeaseMonths());
            listing.setMaximumLeaseMonths(request.maximumLeaseMonths());
            listing.setLeaseFlexibility(request.leaseFlexibility());
            listing.setParkingType(request.parkingType());
            listing.setLaundryType(request.laundryType());
            listing.setAmenities(request.amenities());
            listing.setPetPolicy(request.petPolicy());
            listing.setSmokingPolicy(request.smokingPolicy());
            listing.setGuestPolicy(request.guestPolicy());
        }
        listing.setRoomType(request.roomType());
        listing.setGenderPreference(request.genderPreference());
        listing.setExactAddress(trimToNull(request.exactAddress()));
    }

    private boolean shouldReplaceEnhancedFields(ListingRequest request) {
        if (request.replaceEnhancedFields() != null) {
            return request.replaceEnhancedFields();
        }
        return hasEnhancedFields(request);
    }

    private boolean hasEnhancedFields(ListingRequest request) {
        return request.securityDeposit() != null
                || request.estimatedMonthlyUtilities() != null
                || request.additionalFees() != null
                || request.additionalFeesDescription() != null
                || request.propertyType() != null
                || request.totalBedrooms() != null
                || request.bedroomsAvailable() != null
                || request.totalBathrooms() != null
                || request.propertySquareFeet() != null
                || request.furnishedStatus() != null
                || request.bathroomType() != null
                || request.roomSquareFeet() != null
                || request.minimumLeaseMonths() != null
                || request.maximumLeaseMonths() != null
                || request.leaseFlexibility() != null
                || request.parkingType() != null
                || request.laundryType() != null
                || (request.amenities() != null && !request.amenities().isEmpty())
                || request.petPolicy() != null
                || request.smokingPolicy() != null
                || request.guestPolicy() != null;
    }

    private String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private boolean isForeignKeyViolation(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException && "23503".equals(sqlException.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
