package com.santosh.roommate_marketplace_api.listing.controller;

import com.santosh.roommate_marketplace_api.listing.dto.ListingDisclosureRequest;
import com.santosh.roommate_marketplace_api.listing.dto.OwnerListingResponse;
import com.santosh.roommate_marketplace_api.listing.service.ListingDisclosureService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/listings")
@Tag(name = "Listing Disclosure", description = "Sublease and landlord-approval disclosure for a listing")
public class ListingDisclosureController {

    private final ListingDisclosureService disclosureService;

    public ListingDisclosureController(ListingDisclosureService disclosureService) {
        this.disclosureService = disclosureService;
    }

    @PutMapping("/{id}/disclosure")
    public OwnerListingResponse update(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody ListingDisclosureRequest request
    ) {
        return disclosureService.update(id, authentication.getName(), request);
    }
}
