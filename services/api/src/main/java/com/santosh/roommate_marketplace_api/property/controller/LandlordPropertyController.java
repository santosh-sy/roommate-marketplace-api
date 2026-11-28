package com.santosh.roommate_marketplace_api.property.controller;

import com.santosh.roommate_marketplace_api.property.dto.PropertyRequest;
import com.santosh.roommate_marketplace_api.property.dto.PropertyResponse;
import com.santosh.roommate_marketplace_api.property.dto.PropertyStatusRequest;
import com.santosh.roommate_marketplace_api.property.dto.UnitRequest;
import com.santosh.roommate_marketplace_api.property.dto.UnitResponse;
import com.santosh.roommate_marketplace_api.property.dto.UnitStatusRequest;
import com.santosh.roommate_marketplace_api.property.service.PropertyService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/landlord")
@Tag(name = "Landlord Properties", description = "Landlord-only property and unit management")
public class LandlordPropertyController {

    private final PropertyService propertyService;

    public LandlordPropertyController(PropertyService propertyService) {
        this.propertyService = propertyService;
    }

    @PostMapping("/properties")
    @ResponseStatus(HttpStatus.CREATED)
    public PropertyResponse createProperty(Authentication auth, @Valid @RequestBody PropertyRequest request) {
        return propertyService.createProperty(auth.getName(), request);
    }

    @GetMapping("/properties")
    public List<PropertyResponse> listProperties(Authentication auth) {
        return propertyService.listProperties(auth.getName());
    }

    @GetMapping("/properties/{id}")
    public PropertyResponse getProperty(Authentication auth, @PathVariable Long id) {
        return propertyService.getProperty(auth.getName(), id);
    }

    @PutMapping("/properties/{id}")
    public PropertyResponse updateProperty(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody PropertyRequest request
    ) {
        return propertyService.updateProperty(auth.getName(), id, request);
    }

    @PatchMapping("/properties/{id}/status")
    public PropertyResponse setPropertyStatus(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody PropertyStatusRequest request
    ) {
        return propertyService.setPropertyStatus(auth.getName(), id, request.status());
    }

    @PostMapping("/properties/{propertyId}/units")
    @ResponseStatus(HttpStatus.CREATED)
    public UnitResponse createUnit(
            Authentication auth,
            @PathVariable Long propertyId,
            @Valid @RequestBody UnitRequest request
    ) {
        return propertyService.createUnit(auth.getName(), propertyId, request);
    }

    @GetMapping("/properties/{propertyId}/units")
    public List<UnitResponse> listUnits(Authentication auth, @PathVariable Long propertyId) {
        return propertyService.listUnits(auth.getName(), propertyId);
    }

    @PutMapping("/units/{unitId}")
    public UnitResponse updateUnit(
            Authentication auth,
            @PathVariable Long unitId,
            @Valid @RequestBody UnitRequest request
    ) {
        return propertyService.updateUnit(auth.getName(), unitId, request);
    }

    @PatchMapping("/units/{unitId}/status")
    public UnitResponse setUnitStatus(
            Authentication auth,
            @PathVariable Long unitId,
            @Valid @RequestBody UnitStatusRequest request
    ) {
        return propertyService.setUnitStatus(auth.getName(), unitId, request.status());
    }

    @PostMapping("/units/{unitId}/join-code")
    public UnitResponse regenerateJoinCode(Authentication auth, @PathVariable Long unitId) {
        return propertyService.regenerateJoinCode(auth.getName(), unitId);
    }
}
