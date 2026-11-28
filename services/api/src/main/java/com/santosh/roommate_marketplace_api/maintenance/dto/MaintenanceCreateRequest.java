package com.santosh.roommate_marketplace_api.maintenance.dto;

import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceCategory;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceUrgency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record MaintenanceCreateRequest(
        @NotNull Long householdId,
        @NotNull MaintenanceCategory category,
        @NotNull MaintenanceUrgency urgency,
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 2000) String description,
        @Size(max = 5) List<@Size(max = 500) String> attachmentUrls
) {
}
