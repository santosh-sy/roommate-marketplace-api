package com.santosh.roommate_marketplace_api.maintenance.controller;

import com.santosh.roommate_marketplace_api.maintenance.dto.MaintenanceResponse;
import com.santosh.roommate_marketplace_api.maintenance.dto.MaintenanceStatusUpdateRequest;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceStatus;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceUrgency;
import com.santosh.roommate_marketplace_api.maintenance.service.MaintenanceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/landlord/maintenance-requests")
@Tag(name = "Landlord Maintenance", description = "Maintenance queue for the landlord's properties")
public class LandlordMaintenanceController {

    private final MaintenanceService maintenanceService;

    public LandlordMaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @GetMapping
    public List<MaintenanceResponse> list(
            Authentication auth,
            @RequestParam(required = false) Long propertyId,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) MaintenanceStatus status,
            @RequestParam(required = false) MaintenanceUrgency urgency
    ) {
        return maintenanceService.listForLandlord(auth.getName(), propertyId, unitId, status, urgency);
    }

    @GetMapping("/{id}")
    public MaintenanceResponse get(Authentication auth, @PathVariable Long id) {
        return maintenanceService.getForLandlord(auth.getName(), id);
    }

    @PostMapping("/{id}/updates")
    @ResponseStatus(HttpStatus.CREATED)
    public MaintenanceResponse update(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody MaintenanceStatusUpdateRequest request
    ) {
        return maintenanceService.addUpdate(auth.getName(), id, request);
    }
}
