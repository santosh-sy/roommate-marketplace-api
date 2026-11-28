package com.santosh.roommate_marketplace_api.maintenance.repository;

import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceUpdate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MaintenanceUpdateRepository extends JpaRepository<MaintenanceUpdate, Long> {

    List<MaintenanceUpdate> findByRequestIdOrderByIdAsc(Long requestId);
}
