package com.smarthealth.model.repo;

import com.smarthealth.model.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    boolean existsByPatientIdAndVisitTimeAndStatusIn(Long patientId, LocalDateTime visitTime, Collection<String> statuses);
    List<Appointment> findByPatientIdOrderByCreatedAtDesc(Long patientId);
}
