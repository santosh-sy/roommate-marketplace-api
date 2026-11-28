package com.santosh.roommate_marketplace_api.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void record(Long actorId, String action, String targetType, Long targetId, String details) {
        AuditLog log = new AuditLog();
        log.setActorId(actorId);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetails(details == null ? null : (details.length() > 1000 ? details.substring(0, 1000) : details));
        repository.save(log);
    }
}
