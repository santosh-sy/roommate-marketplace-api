package com.santosh.roommate_marketplace_api.maintenance.dto;

import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceCategory;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceRequest;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceStatus;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceUrgency;

import java.time.LocalDateTime;
import java.util.List;

public record MaintenanceResponse(
        Long id,
        MaintenanceStatus status,
        MaintenanceCategory category,
        MaintenanceUrgency urgency,
        String title,
        String description,
        Long unitId,
        String unitLabel,
        Long propertyId,
        String propertyName,
        Long householdId,
        String householdName,
        String submittedByName,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<String> attachmentUrls,
        List<MaintenanceUpdateResponse> updates
) {
    public static MaintenanceResponse from(
            MaintenanceRequest r,
            List<String> attachmentUrls,
            List<MaintenanceUpdateResponse> updates
    ) {
        String first = r.getSubmittedBy().getFirstName() == null ? "" : r.getSubmittedBy().getFirstName();
        String last = r.getSubmittedBy().getLastName() == null ? "" : r.getSubmittedBy().getLastName();
        return new MaintenanceResponse(
                r.getId(),
                r.getStatus(),
                r.getCategory(),
                r.getUrgency(),
                r.getTitle(),
                r.getDescription(),
                r.getUnit().getId(),
                r.getUnit().getUnitLabel(),
                r.getUnit().getProperty().getId(),
                r.getUnit().getProperty().getName(),
                r.getHousehold().getId(),
                r.getHousehold().getName(),
                (first + " " + last).trim(),
                r.getCreatedAt(),
                r.getUpdatedAt(),
                attachmentUrls,
                updates
        );
    }
}
