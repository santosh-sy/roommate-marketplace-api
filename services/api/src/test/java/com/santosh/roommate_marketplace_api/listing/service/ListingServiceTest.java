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
import com.santosh.roommate_marketplace_api.listing.entity.GenderPreference;
import com.santosh.roommate_marketplace_api.listing.entity.Amenity;
import com.santosh.roommate_marketplace_api.listing.entity.Listing;
import com.santosh.roommate_marketplace_api.listing.entity.ListingStatus;
import com.santosh.roommate_marketplace_api.listing.entity.PropertyType;
import com.santosh.roommate_marketplace_api.listing.entity.RoomType;
import com.santosh.roommate_marketplace_api.listing.repository.ListingRepository;
import com.santosh.roommate_marketplace_api.message.repository.ConversationRepository;
import com.santosh.roommate_marketplace_api.report.repository.ReportRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.entity.UserType;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.mockito.ArgumentMatchers;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.dao.DataIntegrityViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListingServiceTest {

    @Mock
    private ListingRepository listingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FavoriteRepository favoriteRepository;

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private ReportRepository reportRepository;

    @InjectMocks
    private ListingService listingService;

    @Test
    void createListingAssignsAuthenticatedOwnerAndAvailableStatus() {
        User owner = user("owner@example.com");
        ListingRequest request = validRequest("Private room");

        when(userRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(owner));
        when(listingRepository.save(any(Listing.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OwnerListingResponse response = listingService.createListing("owner@example.com", request);

        assertThat(response.title()).isEqualTo("Private room");
        assertThat(response.status()).isEqualTo(ListingStatus.AVAILABLE);
        assertThat(response.exactAddress()).isEqualTo("123 Private Street");
        verify(listingRepository).save(any(Listing.class));
    }

    @Test
    void studentCannotCreateListing() {
        User student = user("student@example.com");
        student.setUserType(UserType.STUDENT);
        when(userRepository.findByEmailIgnoreCase("student@example.com")).thenReturn(Optional.of(student));

        assertThatThrownBy(() -> listingService.createListing("student@example.com", validRequest("Student listing")))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Landlord account required");
        verify(listingRepository, never()).save(any(Listing.class));
    }

    @Test
    void searchAvailableListingsReturnsPagedAvailableListings() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        when(listingRepository.findAll(ArgumentMatchers.<Specification<Listing>>any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(listing)));

        PagedResponse<ListingResponse> response = listingService.searchAvailableListings(
                emptyCriteria(),
                0,
                10,
                "createdAt,desc"
        );

        assertThat(response.content()).hasSize(1);
        assertThat(response.content().get(0).status()).isEqualTo(ListingStatus.AVAILABLE);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(1);
    }

    @Test
    void searchRejectsInvalidPageSize() {
        assertThatThrownBy(() -> listingService.searchAvailableListings(emptyCriteria(), 0, 51, "createdAt,desc"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Size must be between 1 and 50");
    }

    @Test
    void searchRejectsUnsupportedSortField() {
        assertThatThrownBy(() -> listingService.searchAvailableListings(emptyCriteria(), 0, 10, "exactAddress,desc"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported sort field");
    }

    @Test
    void publicListingMissingOrUnavailableReturnsNotFound() {
        Listing pendingListing = listing(user("owner@example.com"), ListingStatus.PENDING);
        when(listingRepository.findById(1L)).thenReturn(Optional.of(pendingListing));

        assertThatThrownBy(() -> listingService.getPublicListing(1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void ownerCanUpdateListing() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));

        OwnerListingResponse response = listingService.updateListing(1L, "owner@example.com", validRequest("Updated room"));

        assertThat(response.title()).isEqualTo("Updated room");
        assertThat(response.exactAddress()).isEqualTo("123 Private Street");
        assertThat(listing.getTitle()).isEqualTo("Updated room");
    }

    @Test
    void legacyUpdatePreservesPreviouslyStoredEnhancedAttributes() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        listing.setPropertyType(PropertyType.APARTMENT);
        listing.setSecurityDeposit(new BigDecimal("900.00"));
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));

        OwnerListingResponse response = listingService.updateListing(
                1L, "owner@example.com", validRequest("Legacy client update"));

        assertThat(response.propertyType()).isEqualTo(PropertyType.APARTMENT);
        assertThat(response.securityDeposit()).isEqualByComparingTo("900.00");
    }

    @Test
    void explicitReplacementCanClearAllEnhancedAttributesAndAmenities() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        listing.setPropertyType(PropertyType.APARTMENT);
        listing.setSecurityDeposit(new BigDecimal("900.00"));
        listing.setAmenities(Set.of(Amenity.WIFI));
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));

        OwnerListingResponse response = listingService.updateListing(
                1L, "owner@example.com", replacementRequest("Cleared listing", false));

        assertThat(response.propertyType()).isNull();
        assertThat(response.securityDeposit()).isNull();
        assertThat(response.amenities()).isEmpty();
        assertThat(response.exactAddress()).isEqualTo("123 Private Street");
    }

    @Test
    void completeReplacementPreservesEnhancedValuesWhenOnlyTitleChanges() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));

        OwnerListingResponse response = listingService.updateListing(
                1L, "owner@example.com", replacementRequest("Only title changed", true));

        assertThat(response.title()).isEqualTo("Only title changed");
        assertThat(response.propertyType()).isEqualTo(PropertyType.APARTMENT);
        assertThat(response.securityDeposit()).isEqualByComparingTo("900.00");
        assertThat(response.amenities()).containsExactly(Amenity.WIFI);
        assertThat(response.exactAddress()).isEqualTo("123 Private Street");
    }

    @Test
    void nonOwnerCannotUpdateListing() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));

        assertThatThrownBy(() -> listingService.updateListing(1L, "other@example.com", validRequest("Updated room")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void ownerCanChangeStatus() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));

        OwnerListingResponse response = listingService.updateStatus(1L, "owner@example.com", ListingStatus.OCCUPIED);

        assertThat(response.status()).isEqualTo(ListingStatus.OCCUPIED);
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.OCCUPIED);
    }

    @Test
    void ownerCanReadPrivateListingDetails() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.PENDING);
        listing.setExactAddress("123 Private Street");
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));

        OwnerListingResponse response = listingService.getMyListing(1L, "owner@example.com");

        assertThat(response.status()).isEqualTo(ListingStatus.PENDING);
        assertThat(response.exactAddress()).isEqualTo("123 Private Street");
    }

    @Test
    void conversationConflictIsCheckedBeforeFavoriteCleanup() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));
        when(conversationRepository.existsByListingId(1L)).thenReturn(true);

        assertThatThrownBy(() -> listingService.deleteListing(1L, "owner@example.com"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("conversations");
        verify(favoriteRepository, never()).deleteAllByListingId(1L);
        verify(listingRepository, never()).delete(listing);
    }

    @Test
    void residualForeignKeyViolationBecomesConflict() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));
        doThrow(new DataIntegrityViolationException(
                "constraint",
                new SQLException("foreign key violation", "23503")
        )).when(listingRepository).flush();

        assertThatThrownBy(() -> listingService.deleteListing(1L, "owner@example.com"))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Listing cannot be deleted because related records exist");
        verify(favoriteRepository).deleteAllByListingId(1L);
        verify(listingRepository).delete(listing);
    }

    @Test
    void unrelatedDataIntegrityFailureIsNotMisreportedAsConflict() {
        Listing listing = listing(user("owner@example.com"), ListingStatus.AVAILABLE);
        when(listingRepository.findById(1L)).thenReturn(Optional.of(listing));
        DataIntegrityViolationException failure = new DataIntegrityViolationException(
                "unrelated failure",
                new SQLException("serialization failure", "40001")
        );
        doThrow(failure).when(listingRepository).flush();

        assertThatThrownBy(() -> listingService.deleteListing(1L, "owner@example.com"))
                .isSameAs(failure);
    }

    private ListingRequest validRequest(String title) {
        return new ListingRequest(
                title,
                "Clean room near campus.",
                "Boston",
                "Fenway",
                "Northeastern University",
                new BigDecimal("1200.00"),
                true,
                LocalDate.now().plusDays(30),
                RoomType.PRIVATE_ROOM,
                GenderPreference.ANY,
                "123 Private Street"
        );
    }

    private ListingRequest replacementRequest(String title, boolean populated) {
        return new ListingRequest(
                title, "Clean room near campus.", "Boston", "Fenway",
                "Northeastern University", new BigDecimal("1200.00"), true,
                populated ? new BigDecimal("900.00") : null,
                null, null, null,
                populated ? PropertyType.APARTMENT : null,
                null, null, null, null, null, null, null,
                LocalDate.now().plusDays(30), null, null, null, null, null,
                populated ? Set.of(Amenity.WIFI) : Set.of(),
                null, null, null, RoomType.PRIVATE_ROOM, GenderPreference.ANY,
                "123 Private Street", true
        );
    }

    private ListingSearchCriteria emptyCriteria() {
        return new ListingSearchCriteria(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    private Listing listing(User owner, ListingStatus status) {
        Listing listing = new Listing();
        listing.setOwner(owner);
        listing.setTitle("Private room");
        listing.setDescription("Clean room near campus.");
        listing.setCity("Boston");
        listing.setMonthlyRent(new BigDecimal("1200.00"));
        listing.setRoomType(RoomType.PRIVATE_ROOM);
        listing.setGenderPreference(GenderPreference.ANY);
        listing.setStatus(status);
        return listing;
    }

    private User user(String email) {
        User user = new User();
        user.setFirstName("Test");
        user.setLastName("Owner");
        user.setEmail(email);
        user.setPasswordHash("hashed-password");
        user.setUserType(UserType.LANDLORD);
        return user;
    }
}
