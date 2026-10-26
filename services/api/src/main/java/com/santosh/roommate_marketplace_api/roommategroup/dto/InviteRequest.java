package com.santosh.roommate_marketplace_api.roommategroup.dto;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
public record InviteRequest(@NotNull @Positive Long inviteeUserId) {}
