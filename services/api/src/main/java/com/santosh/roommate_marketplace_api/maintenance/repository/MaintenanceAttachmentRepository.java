package com.santosh.roommate_marketplace_api.maintenance.repository;

import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MaintenanceAttachmentRepository extends JpaRepository<MaintenanceAttachment, Long> {

    List<MaintenanceAttachment> findByRequestIdOrderByIdAsc(Long requestId);
}
