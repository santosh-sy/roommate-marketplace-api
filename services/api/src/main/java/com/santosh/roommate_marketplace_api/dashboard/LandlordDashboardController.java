package com.santosh.roommate_marketplace_api.dashboard;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/landlord/dashboard")
@Tag(name = "Landlord Dashboard", description = "Portfolio summary for a landlord")
public class LandlordDashboardController {

    private final LandlordDashboardService dashboardService;

    public LandlordDashboardController(LandlordDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public LandlordDashboardResponse get(Authentication auth) {
        return dashboardService.summarize(auth.getName());
    }
}
