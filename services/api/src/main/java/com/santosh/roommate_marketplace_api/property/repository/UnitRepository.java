package com.santosh.roommate_marketplace_api.property.repository;

import com.santosh.roommate_marketplace_api.property.entity.Unit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UnitRepository extends JpaRepository<Unit, Long> {
    List<Unit> findAllByPropertyIdOrderByCreatedAtAsc(Long propertyId);
    boolean existsByPropertyIdAndLabelKey(Long propertyId, String labelKey);
    boolean existsByPropertyIdAndLabelKeyAndIdNot(Long propertyId, String labelKey, Long id);
}
