package com.santosh.roommate_marketplace_api.roommate.dto;

import com.santosh.roommate_marketplace_api.listing.entity.RoomType;
import com.santosh.roommate_marketplace_api.roommate.entity.*;
import com.santosh.roommate_marketplace_api.user.entity.UserProfile;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record RoommateProfileResponse(
        Long userId, String displayName, String profilePhotoUrl, String bio,
        String preferredCity, String preferredUniversity,
        BigDecimal budgetMin, BigDecimal budgetMax, LocalDate preferredMoveInDate,
        RoomType preferredRoomType, CleanlinessPreference cleanlinessPreference,
        SleepSchedule sleepSchedule, SocialPreference socialPreference,
        GuestPreference guestPreference, SmokingPreference smokingPreference,
        PetPreference petPreference, boolean visible, Instant updatedAt
) {
    public static RoommateProfileResponse from(UserProfile profile) {
        return new RoommateProfileResponse(profile.getUser().getId(), profile.getDisplayName(),
                profile.getProfilePhotoUrl(), profile.getBio(), profile.getCity(), profile.getUniversity(),
                profile.getBudgetMin(), profile.getBudgetMax(), profile.getPreferredMoveInDate(),
                profile.getPreferredRoomType(), profile.getCleanlinessPreference(), profile.getSleepSchedule(),
                profile.getSocialPreference(), profile.getGuestPreference(), profile.getSmokingPreference(),
                profile.getPetPreference(), profile.isRoommateProfileVisible(), profile.getUpdatedAt());
    }
}
