package com.santosh.roommate_marketplace_api.roommategroup.dto;
import com.santosh.roommate_marketplace_api.listing.entity.RoomType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
public record GroupRequest(@NotBlank @Size(max=120) String name, @Size(max=1000) String description,
    @Size(max=120) String preferredCity, @Size(max=160) String preferredUniversity,
    @DecimalMin("0.00") @Digits(integer=8,fraction=2) BigDecimal budgetMin,
    @DecimalMin("0.00") @Digits(integer=8,fraction=2) BigDecimal budgetMax,
    LocalDate targetMoveInDate, RoomType preferredRoomType) {}
