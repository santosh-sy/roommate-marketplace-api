package com.santosh.roommate_marketplace_api.rent.dto;

import com.santosh.roommate_marketplace_api.rent.entity.RentRecord;
import com.santosh.roommate_marketplace_api.rent.entity.RentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record RentRecordResponse(
        Long id,
        Long unitId,
        String unitLabel,
        Long propertyId,
        String propertyName,
        Long householdId,
        String householdName,
        BigDecimal amountDue,
        BigDecimal amountPaid,
        BigDecimal balance,
        LocalDate dueDate,
        LocalDate paymentDate,
        String paymentMethod,
        String notes,
        RentStatus status,
        String dataSource,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    /** Rent is typed in by the landlord; it is never verified against a bank. */
    public static final String LANDLORD_ENTERED = "LANDLORD_ENTERED";

    public static RentRecordResponse from(RentRecord r, LocalDate today) {
        BigDecimal balance = r.getAmountDue().subtract(r.getAmountPaid()).max(BigDecimal.ZERO);
        return new RentRecordResponse(
                r.getId(),
                r.getUnit().getId(),
                r.getUnit().getUnitLabel(),
                r.getUnit().getProperty().getId(),
                r.getUnit().getProperty().getName(),
                r.getHousehold().getId(),
                r.getHousehold().getName(),
                r.getAmountDue(),
                r.getAmountPaid(),
                balance,
                r.getDueDate(),
                r.getPaymentDate(),
                r.getPaymentMethod(),
                r.getNotes(),
                RentStatus.derive(r.getAmountDue(), r.getAmountPaid(), r.getDueDate(), today),
                LANDLORD_ENTERED,
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }
}
