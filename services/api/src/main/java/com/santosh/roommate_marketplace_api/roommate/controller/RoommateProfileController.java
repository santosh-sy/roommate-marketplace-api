package com.santosh.roommate_marketplace_api.roommate.controller;

import com.santosh.roommate_marketplace_api.common.dto.PagedResponse;
import com.santosh.roommate_marketplace_api.roommate.dto.*;
import com.santosh.roommate_marketplace_api.roommate.service.RoommateProfileService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/roommate-profiles")
public class RoommateProfileController {
    private final RoommateProfileService service;
    public RoommateProfileController(RoommateProfileService service) { this.service = service; }

    @GetMapping("/me")
    public RoommateProfileResponse mine(Authentication auth) { return service.mine(auth.getName()); }

    @PutMapping("/me")
    public RoommateProfileResponse update(Authentication auth, @Valid @RequestBody RoommateProfileRequest request) {
        return service.update(auth.getName(), request);
    }

    @PatchMapping("/me/visibility")
    public RoommateProfileResponse visibility(Authentication auth, @Valid @RequestBody RoommateProfileVisibilityRequest request) {
        return service.visibility(auth.getName(), request.visible());
    }

    @GetMapping
    public PagedResponse<RoommateProfileResponse> discover(Authentication auth,
            @RequestParam(required = false) String city, @RequestParam(required = false) String university,
            @RequestParam(required = false) BigDecimal budgetMin, @RequestParam(required = false) BigDecimal budgetMax,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate moveInBy,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        String excludedEmail = auth != null && auth.isAuthenticated() ? auth.getName() : null;
        return service.discover(city, university, budgetMin, budgetMax, moveInBy, page, size, excludedEmail);
    }

    @GetMapping("/{userId}")
    public RoommateProfileResponse publicProfile(@PathVariable Long userId) { return service.publicProfile(userId); }
}
