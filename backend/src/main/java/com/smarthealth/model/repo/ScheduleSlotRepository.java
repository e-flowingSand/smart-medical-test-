package com.smarthealth.model.repo;

import com.smarthealth.model.ScheduleSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface ScheduleSlotRepository extends JpaRepository<ScheduleSlot, Long> {
    List<ScheduleSlot> findBySlotDateBetweenOrderByStartTimeAsc(LocalDate start, LocalDate end);
}
