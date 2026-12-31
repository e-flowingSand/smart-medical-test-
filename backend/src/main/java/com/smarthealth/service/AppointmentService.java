package com.smarthealth.service;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.Appointment;
import com.smarthealth.model.ScheduleSlot;
import com.smarthealth.model.User;
import com.smarthealth.model.repo.AppointmentRepository;
import com.smarthealth.model.repo.ScheduleSlotRepository;
import com.smarthealth.model.repo.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class AppointmentService {

    private final ScheduleSlotRepository slotRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final int advanceDays;
    private final int cancelHoursBefore;
    private final int noShowThreshold;
    private final int noShowLockDays;

    public AppointmentService(ScheduleSlotRepository slotRepository,
                              AppointmentRepository appointmentRepository,
                              UserRepository userRepository,
                              AuditLogService auditLogService,
                              @Value("${app.rules.advance-booking-days:7}") int advanceDays,
                              @Value("${app.rules.cancel-hours-before:2}") int cancelHoursBefore,
                              @Value("${app.rules.no-show-threshold:3}") int noShowThreshold,
                              @Value("${app.rules.no-show-lock-days:30}") int noShowLockDays) {
        this.slotRepository = slotRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.advanceDays = advanceDays;
        this.cancelHoursBefore = cancelHoursBefore;
        this.noShowThreshold = noShowThreshold;
        this.noShowLockDays = noShowLockDays;
    }

    public List<ScheduleSlot> listAvailableSlots() {
        LocalDate today = LocalDate.now();
        return slotRepository.findBySlotDateBetweenOrderByStartTimeAsc(today, today.plusDays(advanceDays));
    }

    public List<Appointment> listPatientAppointments(Long patientId) {
        return appointmentRepository.findByPatientIdOrderByCreatedAtDesc(patientId);
    }

    @Transactional
    public Appointment createAppointment(Long patientId, Long slotId) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "患者账号不存在"));
        if (!patient.isVerified()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "UNVERIFIED_PATIENT", "请先完成医院实名白名单双重校验后再挂号");
        }
        LocalDateTime now = LocalDateTime.now();
        if (patient.getBookingLockedUntil() != null && now.isBefore(patient.getBookingLockedUntil())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "BOOKING_LOCKED",
                    "因累计爽约达到 3 次，预约功能已锁定 30 天，解锁时间：" + patient.getBookingLockedUntil());
        }

        ScheduleSlot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "SLOT_NOT_FOUND", "号源不存在"));
        LocalDate maxDate = LocalDate.now().plusDays(advanceDays);
        if (slot.getSlotDate().isAfter(maxDate) || slot.getSlotDate().isBefore(LocalDate.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "OUT_OF_WINDOW", "仅开放未来 7 天内的号源预约");
        }
        if (slot.getRemainingQuota() <= 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "QUOTA_EXHAUSTED", "当前时段号源已约满");
        }
        boolean duplicate = appointmentRepository.existsByPatientIdAndVisitTimeAndStatusIn(
                patientId, slot.getStartTime(), List.of("PENDING_PAY", "PAID", "COMPLETED"));
        if (duplicate) {
            throw new BusinessException(HttpStatus.CONFLICT, "DUPLICATE_SLOT", "同一就诊时段每位患者限挂一个号");
        }

        slot.setRemainingQuota(slot.getRemainingQuota() - 1);
        slotRepository.save(slot);

        Appointment appt = new Appointment();
        appt.setAppointmentNo("APT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        appt.setPatientId(patientId);
        appt.setDoctorId(slot.getDoctorId());
        appt.setSlotId(slotId);
        appt.setDepartment(slot.getDepartment());
        appt.setVisitTime(slot.getStartTime());
        appt.setFee(slot.getFee());
        appt.setStatus("PENDING_PAY");
        Appointment saved = appointmentRepository.save(appt);

        auditLogService.record(patientId, "PATIENT", "CREATE_APPOINTMENT", "APPOINTMENT",
                saved.getAppointmentNo(), "创建挂号单，科室=" + slot.getDepartment(), "SUCCESS");
        return saved;
    }

    @Transactional
    public Appointment payCallback(Long appointmentId) {
        Appointment appt = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "APPOINTMENT_NOT_FOUND", "挂号单不存在"));
        if ("PAID".equals(appt.getStatus())) {
            return appt;
        }
        if (!"PENDING_PAY".equals(appt.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "当前状态不可支付：" + appt.getStatus());
        }
        appt.setStatus("PAID");
        appt.setPaidAt(LocalDateTime.now());
        Appointment saved = appointmentRepository.save(appt);
        auditLogService.record(appt.getPatientId(), "PATIENT", "PAY_APPOINTMENT", "APPOINTMENT",
                appt.getAppointmentNo(), "挂号费支付回调确认", "SUCCESS");
        return saved;
    }

    @Transactional
    public Appointment cancelAppointment(Long patientId, Long appointmentId, String reason) {
        Appointment appt = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "APPOINTMENT_NOT_FOUND", "挂号单不存在"));
        if (!appt.getPatientId().equals(patientId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权操作他人挂号单");
        }
        if (!"PENDING_PAY".equals(appt.getStatus()) && !"PAID".equals(appt.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "当前状态不可退号");
        }
        if (LocalDateTime.now().plusHours(cancelHoursBefore).isAfter(appt.getVisitTime())) {
            throw new BusinessException(HttpStatus.CONFLICT, "CANCEL_TOO_LATE", "退号须至少提前 2 小时操作");
        }
        appt.setStatus("CANCELLED");
        appt.setCancelReason(reason == null ? "患者主动退号" : reason);
        Appointment saved = appointmentRepository.save(appt);

        slotRepository.findById(appt.getSlotId()).ifPresent(slot -> {
            slot.setRemainingQuota(slot.getRemainingQuota() + 1);
            slotRepository.save(slot);
        });
        auditLogService.record(patientId, "PATIENT", "CANCEL_APPOINTMENT", "APPOINTMENT",
                appt.getAppointmentNo(), "提前退号成功并释放号源", "SUCCESS");
        return saved;
    }

    @Transactional
    public Appointment markNoShow(Long operatorId, Long appointmentId) {
        Appointment appt = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "APPOINTMENT_NOT_FOUND", "挂号单不存在"));
        appt.setStatus("NO_SHOW");
        Appointment saved = appointmentRepository.save(appt);

        User patient = userRepository.findById(appt.getPatientId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "患者不存在"));
        int count = patient.getNoShowCount() + 1;
        patient.setNoShowCount(count);
        if (count >= noShowThreshold) {
            patient.setBookingLockedUntil(LocalDateTime.now().plusDays(noShowLockDays));
        }
        userRepository.save(patient);
        auditLogService.record(operatorId, "ADMIN", "MARK_NO_SHOW", "APPOINTMENT",
                appt.getAppointmentNo(), "登记爽约，累计次数=" + count, "SUCCESS");
        return saved;
    }
}
