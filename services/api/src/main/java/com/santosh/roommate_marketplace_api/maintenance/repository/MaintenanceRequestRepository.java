package com.santosh.roommate_marketplace_api.maintenance.repository;

import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, Long> {

    List<MaintenanceRequest> findByUnitPropertyLandlordIdOrderByCreatedAtDesc(Long landlordId);

    Optional<MaintenanceRequest> findByIdAndUnitPropertyLandlordId(Long id, Long landlordId);

    List<MaintenanceRequest> findByHouseholdIdInOrderByCreatedAtDesc(Collection<Long> householdIds);
}
