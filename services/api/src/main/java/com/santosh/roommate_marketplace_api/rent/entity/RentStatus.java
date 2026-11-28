package com.santosh.roommate_marketplace_api.rent.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Rent status is derived from the entered amounts and the due date; it is never stored. */
public enum RentStatus {
    PENDING,
    PARTIALLY_PAID,
    PAID,
    OVERDUE;

    public static RentStatus derive(BigDecimal amountDue, BigDecimal amountPaid, LocalDate dueDate, LocalDate today) {
        BigDecimal paid = amountPaid == null ? BigDecimal.ZERO : amountPaid;
        if (paid.compareTo(amountDue) >= 0) {
            return PAID;
        }
        if (dueDate.isBefore(today)) {
            return OVERDUE;
        }
        if (paid.signum() > 0) {
            return PARTIALLY_PAID;
        }
        return PENDING;
    }
}
