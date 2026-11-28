package com.santosh.roommate_marketplace_api.maintenance.dto;

import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceStatus;
import jakarta.validation.constraints.Size;

/** Landlord update: a new status, a comment, or both. */
public record MaintenanceStatusUpdateRequest(
        MaintenanceStatus status,
        @Size(max = 1000) String comment
) {
}
