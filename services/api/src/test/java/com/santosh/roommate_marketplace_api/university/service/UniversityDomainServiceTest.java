package com.santosh.roommate_marketplace_api.university.service;

import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ConflictException;
import com.santosh.roommate_marketplace_api.university.dto.UniversityDomainRequest;
import com.santosh.roommate_marketplace_api.university.dto.UniversityDomainResponse;
import com.santosh.roommate_marketplace_api.university.entity.UniversityDomain;
import com.santosh.roommate_marketplace_api.university.repository.UniversityDomainRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniversityDomainServiceTest {

    @Mock
    private UniversityDomainRepository repository;

    private UniversityDomainService enforcing() {
        return new UniversityDomainService(repository, true);
    }

    @Test
    void approvedExactDomainIsAccepted() {
        when(repository.existsByDomainAndActiveTrue("osu.edu")).thenReturn(true);

        assertThat(enforcing().isApprovedEmail("Student@OSU.edu")).isTrue();
    }

    @Test
    void subdomainOfApprovedDomainIsAccepted() {
        when(repository.existsByDomainAndActiveTrue("mail.osu.edu")).thenReturn(false);
        when(repository.existsByDomainAndActiveTrue("osu.edu")).thenReturn(true);

        assertThat(enforcing().isApprovedEmail("student@mail.osu.edu")).isTrue();
    }

    @Test
    void unknownDomainIsRejected() {
        when(repository.existsByDomainAndActiveTrue("example.com")).thenReturn(false);

        assertThat(enforcing().isApprovedEmail("student@example.com")).isFalse();
        assertThatThrownBy(() -> enforcing().assertTenantEmailAllowed("student@example.com"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void malformedEmailIsRejected() {
        assertThat(enforcing().isApprovedEmail("not-an-email")).isFalse();
        assertThat(enforcing().isApprovedEmail(null)).isFalse();
    }

    @Test
    void checkIsSkippedWhenEnforcementIsDisabled() {
        new UniversityDomainService(repository, false).assertTenantEmailAllowed("student@example.com");

        verify(repository, never()).existsByDomainAndActiveTrue(any());
    }

    @Test
    void createNormalizesAndStoresDomain() {
        when(repository.existsByDomain("osu.edu")).thenReturn(false);
        when(repository.save(any(UniversityDomain.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UniversityDomainResponse response = enforcing()
                .create(new UniversityDomainRequest("  @OSU.edu ", " The Ohio State University "));

        assertThat(response.domain()).isEqualTo("osu.edu");
        assertThat(response.universityName()).isEqualTo("The Ohio State University");
        assertThat(response.active()).isTrue();
    }

    @Test
    void createRejectsDuplicateAndInvalidDomains() {
        when(repository.existsByDomain("osu.edu")).thenReturn(true);

        assertThatThrownBy(() -> enforcing().create(new UniversityDomainRequest("osu.edu", "OSU")))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> enforcing().create(new UniversityDomainRequest("not a domain", "OSU")))
                .isInstanceOf(BadRequestException.class);
    }
}
