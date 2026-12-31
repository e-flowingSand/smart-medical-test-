package com.smarthealth.service;

import com.smarthealth.model.AuditLog;
import com.smarthealth.model.repo.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final PrivacyCryptoService cryptoService;

    public AuditLogService(AuditLogRepository auditLogRepository, PrivacyCryptoService cryptoService) {
        this.auditLogRepository = auditLogRepository;
        this.cryptoService = cryptoService;
    }

    public AuditLog record(Long actorId, String actorRole, String action, String resourceType,
                           String resourceId, String detail, String result) {
        AuditLog log = new AuditLog();
        log.setActorId(actorId);
        log.setActorRole(actorRole == null ? "ANONYMOUS" : actorRole);
        log.setAction(action);
        log.setResourceType(resourceType);
        log.setResourceId(resourceId);
        log.setMaskedDetail(cryptoService.scrubFreeText(detail));
        log.setResult(result);
        return auditLogRepository.save(log);
    }

    public List<AuditLog> latestLogs() {
        return auditLogRepository.findTop200ByOrderByCreatedAtDesc();
    }
}
