package com.santosh.roommate_marketplace_api.property.repository;

import com.santosh.roommate_marketplace_api.property.entity.Unit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UnitRepository extends JpaRepository<Unit, Long> {

    List<Unit> findByPropertyIdOrderByUnitLabelAsc(Long propertyId);

    Optional<Unit> findByIdAndPropertyLandlordId(Long id, Long landlordId);

    Optional<Unit> findByJoinCode(String joinCode);

    boolean existsByJoinCode(String joinCode);

    boolean existsByPropertyIdAndUnitLabelIgnoreCase(Long propertyId, String unitLabel);

    long countByPropertyId(Long propertyId);

    List<Unit> findByPropertyLandlordId(Long landlordId);
}
