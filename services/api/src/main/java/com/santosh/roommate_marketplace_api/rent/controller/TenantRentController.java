package com.santosh.roommate_marketplace_api.rent.controller;

import com.santosh.roommate_marketplace_api.rent.dto.RentRecordResponse;
import com.santosh.roommate_marketplace_api.rent.service.RentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tenant/rent-records")
@Tag(name = "Tenant Rent", description = "Read-only rent view for the tenant's households")
public class TenantRentController {

    private final RentService rentService;

    public TenantRentController(RentService rentService) {
        this.rentService = rentService;
    }

    @GetMapping
    public List<RentRecordResponse> list(Authentication auth) {
        return rentService.listForTenant(auth.getName());
    }
}
