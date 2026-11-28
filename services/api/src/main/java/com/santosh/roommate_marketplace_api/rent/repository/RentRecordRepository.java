package com.santosh.roommate_marketplace_api.rent.repository;

import com.santosh.roommate_marketplace_api.rent.entity.RentRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RentRecordRepository extends JpaRepository<RentRecord, Long> {

    List<RentRecord> findByUnitPropertyLandlordIdOrderByDueDateDesc(Long landlordId);

    Optional<RentRecord> findByIdAndUnitPropertyLandlordId(Long id, Long landlordId);

    List<RentRecord> findByHouseholdIdInOrderByDueDateDesc(Collection<Long> householdIds);
}
