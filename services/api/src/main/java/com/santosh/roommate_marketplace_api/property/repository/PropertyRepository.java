package com.santosh.roommate_marketplace_api.property.repository;

import com.santosh.roommate_marketplace_api.property.entity.Property;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PropertyRepository extends JpaRepository<Property, Long> {

    List<Property> findByLandlordIdOrderByCreatedAtDesc(Long landlordId);

    Optional<Property> findByIdAndLandlordId(Long id, Long landlordId);
}
