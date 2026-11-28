package com.santosh.roommate_marketplace_api.property.controller;

import com.santosh.roommate_marketplace_api.property.dto.OccupancyRequestRequest;
import com.santosh.roommate_marketplace_api.property.dto.OccupancyResponse;
import com.santosh.roommate_marketplace_api.property.service.OccupancyService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tenant")
@Tag(name = "Tenant Occupancy", description = "Tenant-only view and workflow for linking a household to a unit")
public class TenantOccupancyController {

    private final OccupancyService occupancyService;

    public TenantOccupancyController(OccupancyService occupancyService) {
        this.occupancyService = occupancyService;
    }

    @GetMapping("/occupancies")
    public List<OccupancyResponse> mine(Authentication auth) {
        return occupancyService.listForTenant(auth.getName());
    }

    @PostMapping("/occupancy-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public OccupancyResponse request(Authentication auth, @Valid @RequestBody OccupancyRequestRequest request) {
        return occupancyService.requestByCode(auth.getName(), request.householdId(), request.unitCode());
    }

    @PostMapping("/occupancies/{id}/accept")
    public OccupancyResponse accept(Authentication auth, @PathVariable Long id) {
        return occupancyService.tenantAccept(auth.getName(), id);
    }

    @PostMapping("/occupancies/{id}/decline")
    public OccupancyResponse decline(Authentication auth, @PathVariable Long id) {
        return occupancyService.tenantDecline(auth.getName(), id);
    }
}
