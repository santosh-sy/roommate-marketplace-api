package com.santosh.roommate_marketplace_api.property.controller;

import com.santosh.roommate_marketplace_api.property.dto.PropertyRequest;
import com.santosh.roommate_marketplace_api.property.dto.PropertyResponse;
import com.santosh.roommate_marketplace_api.property.dto.PropertyStatusRequest;
import com.santosh.roommate_marketplace_api.property.dto.UnitRequest;
import com.santosh.roommate_marketplace_api.property.dto.UnitResponse;
import com.santosh.roommate_marketplace_api.property.dto.UnitStatusRequest;
import com.santosh.roommate_marketplace_api.property.service.PropertyService;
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
@RequestMapping("/api/properties")
public class PropertyController {
    private final PropertyService service;

    public PropertyController(PropertyService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PropertyResponse create(Authentication auth, @Valid @RequestBody PropertyRequest request) {
        return service.create(auth.getName(), request);
    }

    @GetMapping
    public List<PropertyResponse> mine(Authentication auth) {
        return service.mine(auth.getName());
    }

    @GetMapping("/{propertyId}")
    public PropertyResponse detail(Authentication auth, @PathVariable Long propertyId) {
        return service.detail(auth.getName(), propertyId);
    }

    @PutMapping("/{propertyId}")
    public PropertyResponse update(Authentication auth, @PathVariable Long propertyId,
                                   @Valid @RequestBody PropertyRequest request) {
        return service.update(auth.getName(), propertyId, request);
    }

    @PatchMapping("/{propertyId}/status")
    public PropertyResponse setStatus(Authentication auth, @PathVariable Long propertyId,
                                      @Valid @RequestBody PropertyStatusRequest request) {
        return service.setStatus(auth.getName(), propertyId, request.status());
    }

    @PostMapping("/{propertyId}/units")
    @ResponseStatus(HttpStatus.CREATED)
    public UnitResponse addUnit(Authentication auth, @PathVariable Long propertyId,
                                @Valid @RequestBody UnitRequest request) {
        return service.addUnit(auth.getName(), propertyId, request);
    }

    @GetMapping("/{propertyId}/units")
    public List<UnitResponse> units(Authentication auth, @PathVariable Long propertyId) {
        return service.units(auth.getName(), propertyId);
    }

    @PutMapping("/{propertyId}/units/{unitId}")
    public UnitResponse updateUnit(Authentication auth, @PathVariable Long propertyId, @PathVariable Long unitId,
                                   @Valid @RequestBody UnitRequest request) {
        return service.updateUnit(auth.getName(), propertyId, unitId, request);
    }

    @PatchMapping("/{propertyId}/units/{unitId}/status")
    public UnitResponse setUnitStatus(Authentication auth, @PathVariable Long propertyId, @PathVariable Long unitId,
                                      @Valid @RequestBody UnitStatusRequest request) {
        return service.setUnitStatus(auth.getName(), propertyId, unitId, request.status());
    }
}
