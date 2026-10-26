package com.santosh.roommate_marketplace_api.roommate.dto;

import com.santosh.roommate_marketplace_api.listing.entity.RoomType;
import com.santosh.roommate_marketplace_api.roommate.entity.*;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record RoommateProfileRequest(
        @NotBlank @Size(max = 120) String displayName,
        @Size(max = 500) @Pattern(regexp = "^$|^https://.+", message = "must be blank or start with https://") String profilePhotoUrl,
        @Size(max = 1000) String bio,
        @Size(max = 120) String preferredCity,
        @Size(max = 160) String preferredUniversity,
        @DecimalMin("0.00") BigDecimal budgetMin,
        @DecimalMin("0.00") BigDecimal budgetMax,
        LocalDate preferredMoveInDate,
        RoomType preferredRoomType,
        CleanlinessPreference cleanlinessPreference,
        SleepSchedule sleepSchedule,
        SocialPreference socialPreference,
        GuestPreference guestPreference,
        SmokingPreference smokingPreference,
        PetPreference petPreference
) {
    @AssertTrue(message = "budget maximum must be greater than or equal to budget minimum")
    public boolean isBudgetRangeValid() {
        return budgetMin == null || budgetMax == null || budgetMax.compareTo(budgetMin) >= 0;
    }
}
