package com.smarthealth.model.repo;

import com.smarthealth.model.RxComplianceAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RxComplianceAuditRepository extends JpaRepository<RxComplianceAudit, Long> {
    List<RxComplianceAudit> findByPrescriptionIdOrderByCreatedAtDesc(Long prescriptionId);
    List<RxComplianceAudit> findAllByOrderByCreatedAtDesc();
}
