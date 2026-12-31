package com.smarthealth;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.Appointment;
import com.smarthealth.model.Consultation;
import com.smarthealth.model.ScheduleSlot;
import com.smarthealth.model.User;
import com.smarthealth.model.repo.ScheduleSlotRepository;
import com.smarthealth.model.repo.UserRepository;
import com.smarthealth.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TriageAppointmentConsultationTest {

    @Autowired private AuthService authService;
    @Autowired private WhitelistService whitelistService;
    @Autowired private TriageService triageService;
    @Autowired private AppointmentService appointmentService;
    @Autowired private ConsultationService consultationService;
    @Autowired private ScheduleSlotRepository slotRepository;
    @Autowired private UserRepository userRepository;

    private Long createPatient(String phone, boolean verify) {
        String code = (String) authService.sendSmsCode(phone).get("demoCode");
        Long id = ((Number) ((Map<?, ?>) authService.patientLogin(phone, code).get("user")).get("id")).longValue();
        if (verify) {
            whitelistService.verifyPatientRealName(id, "测试患者甲", "140105199501011234");
        }
        return id;
    }

    @Test
    void testTriageEmergencyHardBlockAndNormal() {
        Long pid = createPatient("13800138101", true);

        Map<String, Object> er = triageService.analyzeSymptoms(pid, "突发剧烈胸痛伴出冷汗");
        assertEquals(true, er.get("emergency"));
        assertEquals(false, er.get("allowBooking"));
        assertEquals(TriageService.EMERGENCY_ALERT, er.get("alertMessage"));

        Map<String, Object> normal = triageService.analyzeSymptoms(pid, "发烧三天、咳嗽、嗓子疼");
        assertEquals(false, normal.get("emergency"));
        assertEquals(true, normal.get("allowBooking"));
        assertEquals("呼吸内科", normal.get("recommendedDepartment"));
        assertTrue(String.valueOf(normal.get("disclaimer")).contains("仅供参考"));

        assertThrows(BusinessException.class, () -> triageService.analyzeSymptoms(pid, "   "));
    }

    @Test
    void testAppointmentRulesCancelAndNoShowLock() {
        Long unverifiedId = createPatient("13800138102", false);
        List<ScheduleSlot> slots = appointmentService.listAvailableSlots();
        assertFalse(slots.isEmpty());
        ScheduleSlot slot = slots.get(0);

        // Unverified blocked
        assertThrows(BusinessException.class, () -> appointmentService.createAppointment(unverifiedId, slot.getId()));

        Long pid = createPatient("13800138103", true);
        Appointment appt = appointmentService.createAppointment(pid, slot.getId());
        assertEquals("PENDING_PAY", appt.getStatus());

        // Duplicate same time slot blocked
        assertThrows(BusinessException.class, () -> appointmentService.createAppointment(pid, slot.getId()));

        // Idempotent pay callback
        Appointment paid1 = appointmentService.payCallback(appt.getId());
        Appointment paid2 = appointmentService.payCallback(appt.getId());
        assertEquals("PAID", paid1.getStatus());
        assertEquals("PAID", paid2.getStatus());

        // Cancel >= 2h succeeds
        Appointment cancelled = appointmentService.cancelAppointment(pid, appt.getId(), "行程变化");
        assertEquals("CANCELLED", cancelled.getStatus());

        // Cancel < 2h blocked
        ScheduleSlot nearSlot = new ScheduleSlot();
        nearSlot.setDoctorId(slot.getDoctorId());
        nearSlot.setDoctorName(slot.getDoctorName());
        nearSlot.setDepartment("呼吸内科");
        nearSlot.setSlotDate(LocalDate.now());
        nearSlot.setTimePeriod("临近时段");
        nearSlot.setStartTime(LocalDateTime.now().plusMinutes(45));
        nearSlot.setTotalQuota(10);
        nearSlot.setRemainingQuota(10);
        nearSlot.setFee(new BigDecimal("25.00"));
        nearSlot = slotRepository.save(nearSlot);
        Appointment nearAppt = appointmentService.createAppointment(pid, nearSlot.getId());
        BusinessException lateEx = assertThrows(BusinessException.class,
                () -> appointmentService.cancelAppointment(pid, nearAppt.getId(), "太晚了"));
        assertEquals("CANCEL_TOO_LATE", lateEx.getErrorCode());

        // 3 no-shows lock 30 days
        User admin = userRepository.findByUsername("admin1").orElseThrow();
        appointmentService.markNoShow(admin.getId(), nearAppt.getId());
        Appointment a2 = appointmentService.createAppointment(pid, slots.get(1).getId());
        appointmentService.markNoShow(admin.getId(), a2.getId());
        Appointment a3 = appointmentService.createAppointment(pid, slots.get(2).getId());
        appointmentService.markNoShow(admin.getId(), a3.getId());

        BusinessException lockedEx = assertThrows(BusinessException.class,
                () -> appointmentService.createAppointment(pid, slots.get(3).getId()));
        assertEquals("BOOKING_LOCKED", lockedEx.getErrorCode());
    }

    @Test
    void testConsultationLifecycleRejectAndTransfer() {
        Long pid = createPatient("13800138104", true);
        List<ScheduleSlot> slots = appointmentService.listAvailableSlots();
        Appointment appt = appointmentService.createAppointment(pid, slots.get(0).getId());

        // Unpaid cannot start consultation
        assertThrows(BusinessException.class,
                () -> consultationService.createConsultation(pid, appt.getId(), "咳嗽", null, null, null));

        appointmentService.payCallback(appt.getId());
        Consultation c = consultationService.createConsultation(pid, appt.getId(), "咳嗽三天伴低热", "无", "青霉素过敏", null);
        assertEquals("WAITING_DOCTOR", c.getStatus());
        assertTrue(c.getPreTriageSummary().contains("咳嗽三天伴低热"));

        // Accept, chat, complete
        User doctor = userRepository.findById(c.getDoctorId()).orElseThrow();
        Consultation inProg = consultationService.doctorAccept(doctor.getId(), c.getId());
        assertEquals("IN_PROGRESS", inProg.getStatus());
        consultationService.sendMessage(doctor.getId(), "DOCTOR", c.getId(), "请问体温最高多少度？");
        assertEquals(2, consultationService.listMessages(c.getId()).size());
        Consultation done = consultationService.doctorComplete(doctor.getId(), c.getId(), "建议居家休息观察");
        assertEquals("COMPLETED", done.getStatus());

        // Reject branch
        Appointment appt2 = appointmentService.payCallback(appointmentService.createAppointment(pid, slots.get(1).getId()).getId());
        Consultation c2 = consultationService.createConsultation(pid, appt2.getId(), "疑难重症", null, null, null);
        assertThrows(BusinessException.class,
                () -> consultationService.doctorRejectOrTransfer(c2.getDoctorId(), c2.getId(), "TRANSFERRED_OFFLINE", ""));
        Consultation transferred = consultationService.doctorRejectOrTransfer(c2.getDoctorId(), c2.getId(), "TRANSFERRED_OFFLINE", "需线下行CT检查");
        assertEquals("TRANSFERRED_OFFLINE", transferred.getStatus());
    }
}
