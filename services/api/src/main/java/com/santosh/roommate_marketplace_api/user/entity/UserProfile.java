package com.santosh.roommate_marketplace_api.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.math.BigDecimal;
import com.santosh.roommate_marketplace_api.listing.entity.RoomType;
import com.santosh.roommate_marketplace_api.roommate.entity.CleanlinessPreference;
import com.santosh.roommate_marketplace_api.roommate.entity.GuestPreference;
import com.santosh.roommate_marketplace_api.roommate.entity.PetPreference;
import com.santosh.roommate_marketplace_api.roommate.entity.SleepSchedule;
import com.santosh.roommate_marketplace_api.roommate.entity.SmokingPreference;
import com.santosh.roommate_marketplace_api.roommate.entity.SocialPreference;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Entity
@Table(name = "user_profiles")
public class UserProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "profile_photo_url", length = 500)
    private String profilePhotoUrl;

    @Column(length = 160)
    private String university;

    @Column(length = 1000)
    private String bio;

    @Column(length = 120)
    private String city;

    @Column(name = "roommate_preferences", length = 1000)
    private String roommatePreferences;

    @Column(name = "budget_min", precision = 10, scale = 2)
    private BigDecimal budgetMin;

    @Column(name = "budget_max", precision = 10, scale = 2)
    private BigDecimal budgetMax;

    @Column(name = "preferred_move_in_date")
    private LocalDate preferredMoveInDate;

    @Enumerated(EnumType.STRING) @Column(name = "preferred_room_type", length = 30)
    private RoomType preferredRoomType;

    @Enumerated(EnumType.STRING) @Column(name = "cleanliness_preference", length = 30)
    private CleanlinessPreference cleanlinessPreference;
    @Enumerated(EnumType.STRING) @Column(name = "sleep_schedule", length = 30)
    private SleepSchedule sleepSchedule;
    @Enumerated(EnumType.STRING) @Column(name = "social_preference", length = 30)
    private SocialPreference socialPreference;
    @Enumerated(EnumType.STRING) @Column(name = "guest_preference", length = 30)
    private GuestPreference guestPreference;
    @Enumerated(EnumType.STRING) @Column(name = "smoking_preference", length = 30)
    private SmokingPreference smokingPreference;
    @Enumerated(EnumType.STRING) @Column(name = "pet_preference", length = 30)
    private PetPreference petPreference;

    @Column(name = "roommate_profile_visible", nullable = false)
    private boolean roommateProfileVisible;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getProfilePhotoUrl() {
        return profilePhotoUrl;
    }

    public void setProfilePhotoUrl(String profilePhotoUrl) {
        this.profilePhotoUrl = profilePhotoUrl;
    }

    public String getUniversity() {
        return university;
    }

    public void setUniversity(String university) {
        this.university = university;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getRoommatePreferences() {
        return roommatePreferences;
    }

    public void setRoommatePreferences(String roommatePreferences) {
        this.roommatePreferences = roommatePreferences;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Instant getUpdatedAt() { return updatedAt; }
    public BigDecimal getBudgetMin() { return budgetMin; }
    public void setBudgetMin(BigDecimal value) { budgetMin = value; }
    public BigDecimal getBudgetMax() { return budgetMax; }
    public void setBudgetMax(BigDecimal value) { budgetMax = value; }
    public LocalDate getPreferredMoveInDate() { return preferredMoveInDate; }
    public void setPreferredMoveInDate(LocalDate value) { preferredMoveInDate = value; }
    public RoomType getPreferredRoomType() { return preferredRoomType; }
    public void setPreferredRoomType(RoomType value) { preferredRoomType = value; }
    public CleanlinessPreference getCleanlinessPreference() { return cleanlinessPreference; }
    public void setCleanlinessPreference(CleanlinessPreference value) { cleanlinessPreference = value; }
    public SleepSchedule getSleepSchedule() { return sleepSchedule; }
    public void setSleepSchedule(SleepSchedule value) { sleepSchedule = value; }
    public SocialPreference getSocialPreference() { return socialPreference; }
    public void setSocialPreference(SocialPreference value) { socialPreference = value; }
    public GuestPreference getGuestPreference() { return guestPreference; }
    public void setGuestPreference(GuestPreference value) { guestPreference = value; }
    public SmokingPreference getSmokingPreference() { return smokingPreference; }
    public void setSmokingPreference(SmokingPreference value) { smokingPreference = value; }
    public PetPreference getPetPreference() { return petPreference; }
    public void setPetPreference(PetPreference value) { petPreference = value; }
    public boolean isRoommateProfileVisible() { return roommateProfileVisible; }
    public void setRoommateProfileVisible(boolean value) { roommateProfileVisible = value; }
}
