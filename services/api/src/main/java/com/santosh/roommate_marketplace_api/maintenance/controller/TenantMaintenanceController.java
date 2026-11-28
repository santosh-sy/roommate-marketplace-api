package com.santosh.roommate_marketplace_api.maintenance.controller;

import com.santosh.roommate_marketplace_api.maintenance.dto.MaintenanceCreateRequest;
import com.santosh.roommate_marketplace_api.maintenance.dto.MaintenanceResponse;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tenant/maintenance-requests")
@Tag(name = "Tenant Maintenance", description = "Submit and track maintenance requests")
public class TenantMaintenanceController {

    private final MaintenanceService maintenanceService;

    public TenantMaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MaintenanceResponse submit(Authentication auth, @Valid @RequestBody MaintenanceCreateRequest request) {
        return maintenanceService.submit(auth.getName(), request);
    }

    @GetMapping
    public List<MaintenanceResponse> list(Authentication auth) {
        return maintenanceService.listForTenant(auth.getName());
    }

    @GetMapping("/{id}")
    public MaintenanceResponse get(Authentication auth, @PathVariable Long id) {
        return maintenanceService.getForTenant(auth.getName(), id);
    }
}
