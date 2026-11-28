package com.santosh.roommate_marketplace_api.property.controller;

import com.santosh.roommate_marketplace_api.property.dto.InviteHouseholdRequest;
import com.santosh.roommate_marketplace_api.property.dto.OccupancyDateRequest;
import com.santosh.roommate_marketplace_api.property.dto.OccupancyResponse;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyStatus;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/landlord")
@Tag(name = "Landlord Occupancy", description = "Landlord-only occupancy workflow")
public class LandlordOccupancyController {

    private final OccupancyService occupancyService;

    public LandlordOccupancyController(OccupancyService occupancyService) {
        this.occupancyService = occupancyService;
    }

    @GetMapping("/occupancies")
    public List<OccupancyResponse> list(
            Authentication auth,
            @RequestParam(required = false) Long propertyId,
            @RequestParam(required = false) OccupancyStatus status
    ) {
        return occupancyService.listForLandlord(auth.getName(), propertyId, status);
    }

    @PostMapping("/units/{unitId}/occupancies")
    @ResponseStatus(HttpStatus.CREATED)
    public OccupancyResponse invite(
            Authentication auth,
            @PathVariable Long unitId,
            @Valid @RequestBody InviteHouseholdRequest request
    ) {
        return occupancyService.inviteHousehold(auth.getName(), unitId, request.householdId(), request.moveInDate());
    }

    @PostMapping("/occupancies/{id}/approve")
    public OccupancyResponse approve(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody(required = false) OccupancyDateRequest request
    ) {
        LocalDate date = request == null ? null : request.date();
        return occupancyService.landlordApprove(auth.getName(), id, date);
    }

    @PostMapping("/occupancies/{id}/decline")
    public OccupancyResponse decline(Authentication auth, @PathVariable Long id) {
        return occupancyService.landlordDecline(auth.getName(), id);
    }

    @PostMapping("/occupancies/{id}/end")
    public OccupancyResponse end(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody(required = false) OccupancyDateRequest request
    ) {
        LocalDate date = request == null ? null : request.date();
        return occupancyService.endOccupancy(auth.getName(), id, date);
    }
}
