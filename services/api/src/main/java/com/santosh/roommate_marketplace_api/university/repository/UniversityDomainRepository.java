package com.santosh.roommate_marketplace_api.university.repository;

import com.santosh.roommate_marketplace_api.university.entity.UniversityDomain;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UniversityDomainRepository extends JpaRepository<UniversityDomain, Long> {

    boolean existsByDomainAndActiveTrue(String domain);

    boolean existsByDomain(String domain);

    Optional<UniversityDomain> findByDomain(String domain);

    List<UniversityDomain> findAllByOrderByDomainAsc();
}
