package com.santosh.roommate_marketplace_api.property.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UnitRequest(
        @NotBlank @Size(max = 60) String unitLabel,
        @Min(0) @Max(50) Integer bedrooms,
        @DecimalMin("0") @DecimalMax("50") @Digits(integer = 2, fraction = 1) BigDecimal bathrooms,
        @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal monthlyRent,
        @Size(max = 1000) String description
) {
}
