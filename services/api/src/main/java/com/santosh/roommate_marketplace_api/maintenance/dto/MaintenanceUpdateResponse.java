package com.santosh.roommate_marketplace_api.maintenance.dto;

import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceStatus;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceUpdate;

import java.time.LocalDateTime;

public record MaintenanceUpdateResponse(
        Long id,
        MaintenanceStatus status,
        String comment,
        String actorName,
        LocalDateTime createdAt
) {
    public static MaintenanceUpdateResponse from(MaintenanceUpdate u) {
        String first = u.getActor().getFirstName() == null ? "" : u.getActor().getFirstName();
        String last = u.getActor().getLastName() == null ? "" : u.getActor().getLastName();
        return new MaintenanceUpdateResponse(u.getId(), u.getStatus(), u.getComment(), (first + " " + last).trim(), u.getCreatedAt());
    }
}
