package com.santosh.roommate_marketplace_api.university.dto;

import com.santosh.roommate_marketplace_api.university.entity.UniversityDomain;

public record UniversityDomainResponse(
        Long id,
        String domain,
        String universityName,
        boolean active
) {
    public static UniversityDomainResponse from(UniversityDomain entity) {
        return new UniversityDomainResponse(
                entity.getId(),
                entity.getDomain(),
                entity.getUniversityName(),
                entity.isActive()
        );
    }
}
