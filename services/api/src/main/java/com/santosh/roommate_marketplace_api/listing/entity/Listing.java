package com.santosh.roommate_marketplace_api.listing.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.santosh.roommate_marketplace_api.common.entity.BaseEntity;
import com.santosh.roommate_marketplace_api.user.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "listings")
public class Listing extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 3000)
    private String description;

    @Column(nullable = false, length = 120)
    private String city;

    @Column(length = 120)
    private String neighborhood;

    @Column(name = "university_name", length = 160)
    private String universityName;

    @Column(name = "monthly_rent", nullable = false, precision = 10, scale = 2)
    private BigDecimal monthlyRent;

    @Column(name = "utilities_included", nullable = false)
    private boolean utilitiesIncluded = false;

    @Column(name = "security_deposit", precision = 10, scale = 2)
    private BigDecimal securityDeposit;

    @Column(name = "estimated_monthly_utilities", precision = 10, scale = 2)
    private BigDecimal estimatedMonthlyUtilities;

    @Column(name = "additional_fees", precision = 10, scale = 2)
    private BigDecimal additionalFees;

    @Column(name = "additional_fees_description", length = 1000)
    private String additionalFeesDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "property_type", length = 30)
    private PropertyType propertyType;

    @Column(name = "total_bedrooms")
    private Integer totalBedrooms;

    @Column(name = "bedrooms_available")
    private Integer bedroomsAvailable;

    @Column(name = "total_bathrooms", precision = 3, scale = 1)
    private BigDecimal totalBathrooms;

    @Column(name = "property_square_feet")
    private Integer propertySquareFeet;

    @Enumerated(EnumType.STRING)
    @Column(name = "furnished_status", length = 30)
    private FurnishedStatus furnishedStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "bathroom_type", length = 20)
    private BathroomType bathroomType;

    @Column(name = "room_square_feet")
    private Integer roomSquareFeet;

    @Column(name = "available_from")
    private LocalDate availableFrom;

    @Column(name = "minimum_lease_months")
    private Integer minimumLeaseMonths;

    @Column(name = "maximum_lease_months")
    private Integer maximumLeaseMonths;

    @Enumerated(EnumType.STRING)
    @Column(name = "lease_flexibility", length = 30)
    private LeaseFlexibility leaseFlexibility;

    @Enumerated(EnumType.STRING)
    @Column(name = "parking_type", length = 30)
    private ParkingType parkingType;

    @Enumerated(EnumType.STRING)
    @Column(name = "laundry_type", length = 30)
    private LaundryType laundryType;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "listing_amenities", joinColumns = @JoinColumn(name = "listing_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "amenity", nullable = false, length = 40)
    private Set<Amenity> amenities = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "pet_policy", length = 30)
    private PetPolicy petPolicy;

    @Enumerated(EnumType.STRING)
    @Column(name = "smoking_policy", length = 30)
    private SmokingPolicy smokingPolicy;

    @Enumerated(EnumType.STRING)
    @Column(name = "guest_policy", length = 30)
    private GuestPolicy guestPolicy;

    @Enumerated(EnumType.STRING)
    @Column(name = "room_type", nullable = false, length = 30)
    private RoomType roomType = RoomType.OTHER;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender_preference", nullable = false, length = 20)
    private GenderPreference genderPreference = GenderPreference.ANY;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ListingStatus status = ListingStatus.AVAILABLE;

    @Column(name = "exact_address", length = 500)
    @JsonIgnore
    private String exactAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "listing_type", nullable = false, length = 20)
    private ListingType listingType = ListingType.ROOM_AVAILABLE;

    @Enumerated(EnumType.STRING)
    @Column(name = "landlord_approval", nullable = false, length = 30)
    private LandlordApproval landlordApproval = LandlordApproval.NOT_DISCLOSED;

    @Column(name = "approval_notes", length = 500)
    private String approvalNotes;

    /** Optional links to the lister's household and unit. Validated by ListingDisclosureService. */
    @Column(name = "household_id")
    private Long householdId;

    @Column(name = "unit_id")
    private Long unitId;

    @OneToMany(mappedBy = "listing", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ListingImage> images = new ArrayList<>();

    public User getOwner() {
        return owner;
    }

    public void setOwner(User owner) {
        this.owner = owner;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getNeighborhood() {
        return neighborhood;
    }

    public void setNeighborhood(String neighborhood) {
        this.neighborhood = neighborhood;
    }

    public String getUniversityName() {
        return universityName;
    }

    public void setUniversityName(String universityName) {
        this.universityName = universityName;
    }

    public BigDecimal getMonthlyRent() {
        return monthlyRent;
    }

    public void setMonthlyRent(BigDecimal monthlyRent) {
        this.monthlyRent = monthlyRent;
    }

    public boolean isUtilitiesIncluded() {
        return utilitiesIncluded;
    }

    public void setUtilitiesIncluded(boolean utilitiesIncluded) {
        this.utilitiesIncluded = utilitiesIncluded;
    }

    public BigDecimal getSecurityDeposit() { return securityDeposit; }
    public void setSecurityDeposit(BigDecimal securityDeposit) { this.securityDeposit = securityDeposit; }
    public BigDecimal getEstimatedMonthlyUtilities() { return estimatedMonthlyUtilities; }
    public void setEstimatedMonthlyUtilities(BigDecimal value) { this.estimatedMonthlyUtilities = value; }
    public BigDecimal getAdditionalFees() { return additionalFees; }
    public void setAdditionalFees(BigDecimal additionalFees) { this.additionalFees = additionalFees; }
    public String getAdditionalFeesDescription() { return additionalFeesDescription; }
    public void setAdditionalFeesDescription(String value) { this.additionalFeesDescription = value; }
    public PropertyType getPropertyType() { return propertyType; }
    public void setPropertyType(PropertyType propertyType) { this.propertyType = propertyType; }
    public Integer getTotalBedrooms() { return totalBedrooms; }
    public void setTotalBedrooms(Integer totalBedrooms) { this.totalBedrooms = totalBedrooms; }
    public Integer getBedroomsAvailable() { return bedroomsAvailable; }
    public void setBedroomsAvailable(Integer bedroomsAvailable) { this.bedroomsAvailable = bedroomsAvailable; }
    public BigDecimal getTotalBathrooms() { return totalBathrooms; }
    public void setTotalBathrooms(BigDecimal totalBathrooms) { this.totalBathrooms = totalBathrooms; }
    public Integer getPropertySquareFeet() { return propertySquareFeet; }
    public void setPropertySquareFeet(Integer propertySquareFeet) { this.propertySquareFeet = propertySquareFeet; }
    public FurnishedStatus getFurnishedStatus() { return furnishedStatus; }
    public void setFurnishedStatus(FurnishedStatus furnishedStatus) { this.furnishedStatus = furnishedStatus; }
    public BathroomType getBathroomType() { return bathroomType; }
    public void setBathroomType(BathroomType bathroomType) { this.bathroomType = bathroomType; }
    public Integer getRoomSquareFeet() { return roomSquareFeet; }
    public void setRoomSquareFeet(Integer roomSquareFeet) { this.roomSquareFeet = roomSquareFeet; }

    public LocalDate getAvailableFrom() {
        return availableFrom;
    }

    public void setAvailableFrom(LocalDate availableFrom) {
        this.availableFrom = availableFrom;
    }

    public Integer getMinimumLeaseMonths() { return minimumLeaseMonths; }
    public void setMinimumLeaseMonths(Integer value) { this.minimumLeaseMonths = value; }
    public Integer getMaximumLeaseMonths() { return maximumLeaseMonths; }
    public void setMaximumLeaseMonths(Integer value) { this.maximumLeaseMonths = value; }
    public LeaseFlexibility getLeaseFlexibility() { return leaseFlexibility; }
    public void setLeaseFlexibility(LeaseFlexibility value) { this.leaseFlexibility = value; }
    public ParkingType getParkingType() { return parkingType; }
    public void setParkingType(ParkingType value) { this.parkingType = value; }
    public LaundryType getLaundryType() { return laundryType; }
    public void setLaundryType(LaundryType value) { this.laundryType = value; }
    public Set<Amenity> getAmenities() { return amenities; }
    public void setAmenities(Set<Amenity> amenities) {
        this.amenities.clear();
        if (amenities != null) this.amenities.addAll(amenities);
    }
    public PetPolicy getPetPolicy() { return petPolicy; }
    public void setPetPolicy(PetPolicy value) { this.petPolicy = value; }
    public SmokingPolicy getSmokingPolicy() { return smokingPolicy; }
    public void setSmokingPolicy(SmokingPolicy value) { this.smokingPolicy = value; }
    public GuestPolicy getGuestPolicy() { return guestPolicy; }
    public void setGuestPolicy(GuestPolicy value) { this.guestPolicy = value; }

    public RoomType getRoomType() {
        return roomType;
    }

    public void setRoomType(RoomType roomType) {
        this.roomType = roomType;
    }

    public GenderPreference getGenderPreference() {
        return genderPreference;
    }

    public void setGenderPreference(GenderPreference genderPreference) {
        this.genderPreference = genderPreference;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public void setStatus(ListingStatus status) {
        this.status = status;
    }

    public String getExactAddress() {
        return exactAddress;
    }

    public void setExactAddress(String exactAddress) {
        this.exactAddress = exactAddress;
    }

    public ListingType getListingType() { return listingType; }
    public void setListingType(ListingType listingType) {
        this.listingType = listingType == null ? ListingType.ROOM_AVAILABLE : listingType;
    }
    public LandlordApproval getLandlordApproval() { return landlordApproval; }
    public void setLandlordApproval(LandlordApproval landlordApproval) {
        this.landlordApproval = landlordApproval == null ? LandlordApproval.NOT_DISCLOSED : landlordApproval;
    }
    public String getApprovalNotes() { return approvalNotes; }
    public void setApprovalNotes(String approvalNotes) { this.approvalNotes = approvalNotes; }
    public Long getHouseholdId() { return householdId; }
    public void setHouseholdId(Long householdId) { this.householdId = householdId; }
    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public List<ListingImage> getImages() {
        return images;
    }

    public void addImage(ListingImage image) {
        images.add(image);
        image.setListing(this);
    }
}
