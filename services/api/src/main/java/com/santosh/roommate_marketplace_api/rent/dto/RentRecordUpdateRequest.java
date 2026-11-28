package com.santosh.roommate_marketplace_api.rent.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Partial update: null fields are left unchanged. */
public record RentRecordUpdateRequest(
        @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal amountDue,
        @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal amountPaid,
        LocalDate dueDate,
        LocalDate paymentDate,
        @Size(max = 60) String paymentMethod,
        @Size(max = 500) String notes
) {
}
