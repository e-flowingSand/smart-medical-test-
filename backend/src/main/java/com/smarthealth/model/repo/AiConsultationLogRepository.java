package com.smarthealth.model.repo;

import com.smarthealth.model.AiConsultationLog;
import com.smarthealth.model.AuditLog;
import com.smarthealth.model.RxComplianceAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface AiConsultationLogRepository extends JpaRepository<AiConsultationLog, Long> {
    List<AiConsultationLog> findByUserIdAndSceneOrderByCreatedAtDesc(Long userId, String scene);
    List<AiConsultationLog> findByUserIdAndSceneAndCreatedAtAfter(Long userId, String scene, LocalDateTime after);
    long countByUserIdAndSceneAndSessionId(Long userId, String scene, String sessionId);
}
