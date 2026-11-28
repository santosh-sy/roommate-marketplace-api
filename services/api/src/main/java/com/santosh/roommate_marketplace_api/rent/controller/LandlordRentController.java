package com.santosh.roommate_marketplace_api.rent.controller;

import com.santosh.roommate_marketplace_api.rent.dto.RentRecordRequest;
import com.santosh.roommate_marketplace_api.rent.dto.RentRecordResponse;
import com.santosh.roommate_marketplace_api.rent.dto.RentRecordUpdateRequest;
import com.santosh.roommate_marketplace_api.rent.entity.RentStatus;
import com.santosh.roommate_marketplace_api.rent.service.RentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/landlord/rent-records")
@Tag(name = "Landlord Rent", description = "Manual rent ledger (landlord-entered, not bank-verified)")
public class LandlordRentController {

    private final RentService rentService;

    public LandlordRentController(RentService rentService) {
        this.rentService = rentService;
    }

    @GetMapping
    public List<RentRecordResponse> list(
            Authentication auth,
            @RequestParam(required = false) Long propertyId,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) RentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return rentService.listForLandlord(auth.getName(), propertyId, unitId, householdId, status, from, to);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RentRecordResponse create(Authentication auth, @Valid @RequestBody RentRecordRequest request) {
        return rentService.create(auth.getName(), request);
    }

    @PutMapping("/{id}")
    public RentRecordResponse update(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody RentRecordUpdateRequest request
    ) {
        return rentService.update(auth.getName(), id, request);
    }
}
