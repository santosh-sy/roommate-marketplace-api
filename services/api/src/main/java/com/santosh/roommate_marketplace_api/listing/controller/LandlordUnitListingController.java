package com.santosh.roommate_marketplace_api.listing.controller;

import com.santosh.roommate_marketplace_api.listing.dto.OwnerListingResponse;
import com.santosh.roommate_marketplace_api.listing.service.UnitListingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/landlord/units")
@Tag(name = "Landlord Unit Listings", description = "Publish a vacant unit to the public Homes listings")
public class LandlordUnitListingController {

    private final UnitListingService service;

    public LandlordUnitListingController(UnitListingService service) {
        this.service = service;
    }

    @GetMapping("/listings")
    public List<UnitListingService.UnitListingSummary> summaries(Authentication authentication) {
        return service.summaries(authentication.getName());
    }

    @DeleteMapping("/{unitId}/listing")
    public OwnerListingResponse unpublish(Authentication authentication, @PathVariable Long unitId) {
        return service.unpublish(authentication.getName(), unitId);
    }

    @PostMapping("/{unitId}/listing")
    @ResponseStatus(HttpStatus.CREATED)
    public OwnerListingResponse publish(Authentication authentication, @PathVariable Long unitId) {
        return service.publish(authentication.getName(), unitId);
    }
}
