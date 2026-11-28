package com.santosh.roommate_marketplace_api.property.repository;

import com.santosh.roommate_marketplace_api.property.entity.Occupancy;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OccupancyRepository extends JpaRepository<Occupancy, Long> {

    List<Occupancy> findByUnitPropertyLandlordIdOrderByCreatedAtDesc(Long landlordId);

    Optional<Occupancy> findByIdAndUnitPropertyLandlordId(Long id, Long landlordId);

    List<Occupancy> findByHouseholdIdInOrderByCreatedAtDesc(Collection<Long> householdIds);

    List<Occupancy> findByUnitIdAndStatus(Long unitId, OccupancyStatus status);

    boolean existsByUnitIdAndStatusIn(Long unitId, Collection<OccupancyStatus> statuses);

    boolean existsByHouseholdIdAndStatus(Long householdId, OccupancyStatus status);

    boolean existsByUnitPropertyIdAndStatus(Long propertyId, OccupancyStatus status);

    long countByUnitPropertyLandlordIdAndStatus(Long landlordId, OccupancyStatus status);
}
