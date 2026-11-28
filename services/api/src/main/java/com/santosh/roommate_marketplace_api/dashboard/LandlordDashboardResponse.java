package com.santosh.roommate_marketplace_api.dashboard;

import java.math.BigDecimal;

public record LandlordDashboardResponse(
        long propertyCount,
        long unitCount,
        long occupiedUnits,
        long vacantUnits,
        long activeHouseholds,
        long activeOccupants,
        long pendingOccupancyRequests,
        long rentPending,
        long rentPartiallyPaid,
        long rentPaid,
        long rentOverdue,
        BigDecimal outstandingBalance,
        long openMaintenance,
        long emergencyMaintenance
) {
}
