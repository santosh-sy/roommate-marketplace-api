package com.santosh.roommate_marketplace_api.listing.dto;

import com.santosh.roommate_marketplace_api.user.entity.User;

import java.time.LocalDateTime;

public record ListingOwnerSummary(
        Long id,
        String displayName,
        String profileImageUrl,
        LocalDateTime memberSince
) {
    public static ListingOwnerSummary from(User owner) {
        String displayName = owner.getProfile() == null ? null : owner.getProfile().getDisplayName();
        if (displayName == null || displayName.isBlank()) {
            displayName = abbreviatedName(owner);
        }
        String profileImage = owner.getProfile() == null ? null : owner.getProfile().getProfilePhotoUrl();
        if (profileImage == null || profileImage.isBlank()) {
            profileImage = owner.getProfilePhotoUrl();
        }
        return new ListingOwnerSummary(owner.getId(), displayName, profileImage, owner.getCreatedAt());
    }

    private static String abbreviatedName(User owner) {
        if (owner.getFirstName() == null || owner.getFirstName().isBlank()) {
            return null;
        }
        if (owner.getLastName() == null || owner.getLastName().isBlank()) {
            return owner.getFirstName();
        }
        return owner.getFirstName() + " " + owner.getLastName().substring(0, 1) + ".";
    }
}
