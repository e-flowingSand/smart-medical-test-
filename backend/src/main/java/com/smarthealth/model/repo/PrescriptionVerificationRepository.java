package com.smarthealth.model.repo;

import com.smarthealth.model.PrescriptionVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PrescriptionVerificationRepository extends JpaRepository<PrescriptionVerification, Long> {
    List<PrescriptionVerification> findAllByOrderByVerifiedAtDesc();
}
