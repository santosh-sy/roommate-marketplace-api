package com.santosh.roommate_marketplace_api.roommate.dto;
import jakarta.validation.constraints.NotNull;
public record RoommateProfileVisibilityRequest(@NotNull Boolean visible) {}
