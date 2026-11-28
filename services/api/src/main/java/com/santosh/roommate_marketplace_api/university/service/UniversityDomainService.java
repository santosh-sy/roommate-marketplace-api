package com.santosh.roommate_marketplace_api.university.service;

import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ConflictException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.university.dto.UniversityDomainRequest;
import com.santosh.roommate_marketplace_api.university.dto.UniversityDomainResponse;
import com.santosh.roommate_marketplace_api.university.entity.UniversityDomain;
import com.santosh.roommate_marketplace_api.university.repository.UniversityDomainRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class UniversityDomainService {

    private static final Pattern DOMAIN_PATTERN =
            Pattern.compile("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$");

    private final UniversityDomainRepository repository;
    private final boolean requireApprovedDomain;

    public UniversityDomainService(
            UniversityDomainRepository repository,
            @Value("${registration.require-approved-university-domain:false}") boolean requireApprovedDomain
    ) {
        this.repository = repository;
        this.requireApprovedDomain = requireApprovedDomain;
    }

    /**
     * Rejects a tenant registration whose email is not on an approved university domain.
     * An address proves only that the domain matches; it does not prove enrollment or identity.
     */
    @Transactional(readOnly = true)
    public void assertTenantEmailAllowed(String email) {
        if (!requireApprovedDomain) {
            return;
        }
        if (!isApprovedEmail(email)) {
            throw new BadRequestException("Tenant accounts require an email address from an approved university domain");
        }
    }

    @Transactional(readOnly = true)
    public boolean isApprovedEmail(String email) {
        if (email == null) {
            return false;
        }
        int at = email.lastIndexOf('@');
        if (at < 0 || at == email.length() - 1) {
            return false;
        }
        String domain = email.substring(at + 1).trim().toLowerCase(Locale.ROOT);
        String candidate = domain;
        while (candidate.contains(".")) {
            if (repository.existsByDomainAndActiveTrue(candidate)) {
                return true;
            }
            candidate = candidate.substring(candidate.indexOf('.') + 1);
        }
        return false;
    }

    @Transactional(readOnly = true)
    public List<UniversityDomainResponse> listAll() {
        return repository.findAllByOrderByDomainAsc().stream()
                .map(UniversityDomainResponse::from)
                .toList();
    }

    @Transactional
    public UniversityDomainResponse create(UniversityDomainRequest request) {
        String domain = normalize(request.domain());
        if (repository.existsByDomain(domain)) {
            throw new ConflictException("This domain is already on the list");
        }
        UniversityDomain entity = new UniversityDomain();
        entity.setDomain(domain);
        entity.setUniversityName(request.universityName().trim());
        entity.setActive(true);
        return UniversityDomainResponse.from(repository.save(entity));
    }

    @Transactional
    public UniversityDomainResponse setActive(Long id, boolean active) {
        UniversityDomain entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("University domain not found"));
        entity.setActive(active);
        return UniversityDomainResponse.from(entity);
    }

    static String normalize(String raw) {
        String domain = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (domain.startsWith("@")) {
            domain = domain.substring(1);
        }
        if (!DOMAIN_PATTERN.matcher(domain).matches()) {
            throw new BadRequestException("Enter a valid domain such as osu.edu");
        }
        return domain;
    }
}
