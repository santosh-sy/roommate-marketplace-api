package com.santosh.roommate_marketplace_api.university.controller;

import com.santosh.roommate_marketplace_api.university.dto.UniversityDomainActiveRequest;
import com.santosh.roommate_marketplace_api.university.dto.UniversityDomainRequest;
import com.santosh.roommate_marketplace_api.university.dto.UniversityDomainResponse;
import com.santosh.roommate_marketplace_api.university.service.UniversityDomainService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/university-domains")
@Tag(name = "Admin University Domains", description = "Admin-only management of approved tenant email domains")
public class AdminUniversityDomainController {

    private final UniversityDomainService service;

    public AdminUniversityDomainController(UniversityDomainService service) {
        this.service = service;
    }

    @GetMapping
    public List<UniversityDomainResponse> list() {
        return service.listAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UniversityDomainResponse create(@Valid @RequestBody UniversityDomainRequest request) {
        return service.create(request);
    }

    @PatchMapping("/{id}/active")
    public UniversityDomainResponse setActive(
            @PathVariable Long id,
            @Valid @RequestBody UniversityDomainActiveRequest request
    ) {
        return service.setActive(id, request.active());
    }
}
