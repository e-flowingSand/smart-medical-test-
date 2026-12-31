package com.smarthealth;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.Appointment;
import com.smarthealth.model.Consultation;
import com.smarthealth.model.Prescription;
import com.smarthealth.model.ScheduleSlot;
import com.smarthealth.model.User;
import com.smarthealth.model.repo.PrescriptionRepository;
import com.smarthealth.model.repo.UserRepository;
import com.smarthealth.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PrescriptionAndAiServicesTest {

    @Autowired private AuthService authService;
    @Autowired private WhitelistService whitelistService;
    @Autowired private AppointmentService appointmentService;
    @Autowired private ConsultationService consultationService;
    @Autowired private PrescriptionService prescriptionService;
    @Autowired private AiHealthAgentService aiHealthAgentService;
    @Autowired private AiClinicalDecisionService aiClinicalDecisionService;
    @Autowired private RxComplianceService rxComplianceService;
    @Autowired private PrescriptionRepository prescriptionRepository;
    @Autowired private UserRepository userRepository;

    private Consultation prepareInProgressConsultation(String phone) {
        String code = (String) authService.sendSmsCode(phone).get("demoCode");
        Long pid = ((Number) ((Map<?, ?>) authService.patientLogin(phone, code).get("user")).get("id")).longValue();
        whitelistService.verifyPatientRealName(pid, "测试患者甲", "140105199501011234");
        ScheduleSlot slot = appointmentService.listAvailableSlots().get(0);
        Appointment appt = appointmentService.payCallback(appointmentService.createAppointment(pid, slot.getId()).getId());
        Consultation c = consultationService.createConsultation(pid, appt.getId(), "咽痛咳嗽3天", "无", "青霉素过敏", null);
        return consultationService.doctorAccept(c.getDoctorId(), c.getId());
    }

    @Test
    void testDualAuthPrescriptionAndPharmacyVerificationBranches() {
        Consultation c = prepareInProgressConsultation("13800138201");
        User pharmacist = userRepository.findByUsername("pharmacist1").orElseThrow();
        User pharmacyStaff = userRepository.findByUsername("pharmacy1").orElseThrow();

        // Must be doctor confirmed
        assertThrows(BusinessException.class, () -> prescriptionService.createPrescription(
                c.getDoctorId(), c.getId(), "急性上呼吸道感染", false,
                List.of(new PrescriptionService.RxItemInput("D004", "10ml", 3, "每日3次", 3, 2))));

        // Restricted drugs (4 categories) all blocked
        for (String restricted : List.of("D901", "D902", "D903", "D904")) {
            BusinessException ex = assertThrows(BusinessException.class, () -> prescriptionService.createPrescription(
                    c.getDoctorId(), c.getId(), "测试禁流转", true,
                    List.of(new PrescriptionService.RxItemInput(restricted, "1片", 1, "每日1次", 3, 1))));
            assertEquals("RESTRICTED_DRUG", ex.getErrorCode());
        }

        // Doctor creates -> PENDING_PHARMACIST (no rxCode yet)
        Map<String, Object> created = prescriptionService.createPrescription(
                c.getDoctorId(), c.getId(), "急性咽炎", true,
                List.of(new PrescriptionService.RxItemInput("D004", "每次10ml", 3, "每日3次", 3, 2)));
        Long rxId = ((Number) created.get("id")).longValue();
        assertEquals("PENDING_PHARMACIST", created.get("status"));
        assertNull(created.get("rxCode"));

        // Pharmacist rejects -> requires reason, then doctor resubmits
        assertThrows(BusinessException.class, () -> prescriptionService.pharmacistReview(pharmacist.getId(), rxId, false, ""));
        Map<String, Object> rejected = prescriptionService.pharmacistReview(pharmacist.getId(), rxId, false, "疗程建议补充说明");
        assertEquals("PHARMACIST_REJECTED", rejected.get("status"));

        Map<String, Object> resubmitted = prescriptionService.resubmitAfterReject(
                c.getDoctorId(), rxId, "急性咽炎（已补充疗程）", true,
                List.of(new PrescriptionService.RxItemInput("D004", "每次10ml", 3, "每日3次", 5, 2)));
        assertEquals("PENDING_PHARMACIST", resubmitted.get("status"));

        // Pharmacist approves -> generates rxCode + signature + 72h expiry
        Map<String, Object> approved = prescriptionService.pharmacistReview(pharmacist.getId(), rxId, true, "审方合格");
        assertEquals("APPROVED", approved.get("status"));
        String rxCode = (String) approved.get("rxCode");
        String rxSig = (String) approved.get("rxSignature");
        assertNotNull(rxCode);
        assertNotNull(rxSig);

        // Patient views own masked prescription
        Map<String, Object> patientView = prescriptionService.getForPatient(c.getPatientId(), rxId);
        assertEquals(rxCode, patientView.get("rxCode"));
        assertEquals("1401**********1234", patientView.get("patientIdCardMasked"));
        assertThrows(BusinessException.class, () -> prescriptionService.getForPatient(999999L, rxId));

        // Pharmacy verification failure branches
        assertThrows(BusinessException.class, () -> prescriptionService.verifyAndDispense(pharmacyStaff.getId(), "RXC-FAKE", rxSig, List.of()));
        BusinessException badSig = assertThrows(BusinessException.class,
                () -> prescriptionService.verifyAndDispense(pharmacyStaff.getId(), rxCode, "tampered", List.of()));
        assertEquals("INVALID_SIGNATURE", badSig.getErrorCode());

        BusinessException badTrace = assertThrows(BusinessException.class,
                () -> prescriptionService.verifyAndDispense(pharmacyStaff.getId(), rxCode, rxSig, List.of("TRC-WRONG")));
        assertEquals("TRACE_CODE_MISMATCH", badTrace.getErrorCode());

        // Valid dispense
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) approved.get("items");
        String expectedTrace = String.valueOf(items.get(0).get("expectedTraceCode"));
        Map<String, Object> dispensed = prescriptionService.verifyAndDispense(pharmacyStaff.getId(), rxCode, rxSig, List.of(expectedTrace));
        assertEquals(true, dispensed.get("verifiedPassed"));
        assertEquals("DISPENSED", dispensed.get("status"));

        // Double dispense blocked
        BusinessException dup = assertThrows(BusinessException.class,
                () -> prescriptionService.verifyAndDispense(pharmacyStaff.getId(), rxCode, rxSig, List.of(expectedTrace)));
        assertEquals("ALREADY_DISPENSED", dup.getErrorCode());

        // Expired prescription blocked
        Prescription rxEntity = prescriptionRepository.findById(rxId).orElseThrow();
        rxEntity.setStatus("APPROVED");
        rxEntity.setExpiresAt(LocalDateTime.now().minusHours(1));
        prescriptionRepository.save(rxEntity);
        BusinessException expired = assertThrows(BusinessException.class,
                () -> prescriptionService.verifyAndDispense(pharmacyStaff.getId(), rxCode, rxSig, List.of(expectedTrace)));
        assertEquals("EXPIRED", expired.getErrorCode());
    }

    @Test
    void testAiHealthAgentClinicalDecisionAndRxComplianceAudit() {
        Consultation c = prepareInProgressConsultation("13800138202");

        // AI Clinical Decision: doctor only, evidence sources present, never writes prescriptions
        long beforeRx = prescriptionRepository.count();
        Map<String, Object> decision = aiClinicalDecisionService.generateDecisionDraft(c.getDoctorId(), c.getId());
        assertEquals(false, decision.get("confirmedByDoctor"));
        assertEquals(false, decision.get("writtenToPrescription"));
        assertNotNull(decision.get("evidenceSources"));
        assertEquals(beforeRx, prescriptionRepository.count());
        assertThrows(BusinessException.class, () -> aiClinicalDecisionService.generateDecisionDraft(99999L, c.getId()));

        // AI Rx Compliance Audit (Innovation): low risk vs 4 high-risk rules
        Map<String, Object> low = rxComplianceService.auditPrescription(
                c.getDoctorId(), "DOCTOR", null, c.getId(), "无", "咽炎",
                List.of(new PrescriptionService.RxItemInput("D004", "10ml", 3, "每日3次", 3, 1)));
        assertEquals("LOW", low.get("riskLevel"));
        assertEquals(false, low.get("hardBlocked"));

        Map<String, Object> high = rxComplianceService.auditPrescription(
                c.getDoctorId(), "DOCTOR", null, c.getId(), "青霉素过敏", "发热",
                List.of(
                        new PrescriptionService.RxItemInput("D001", "0.5g", 5, "每日5次", 3, 1), // allergy + overdose
                        new PrescriptionService.RxItemInput("D002", "0.5g", 2, "每日2次", 3, 1), // duplicate acetaminophen
                        new PrescriptionService.RxItemInput("D003", "1粒", 2, "每日2次", 3, 1),   // duplicate acetaminophen
                        new PrescriptionService.RxItemInput("D901", "30mg", 1, "每日1次", 3, 1)  // restricted narcotic
                ));
        assertEquals("HIGH", high.get("riskLevel"));
        assertEquals(true, high.get("hardBlocked"));
        assertEquals(4, ((List<?>) high.get("findings")).size());

        // AI Health Agent: disclaimer required, emergency/boundary intercept, daily 5-session limit
        assertThrows(BusinessException.class,
                () -> aiHealthAgentService.ask(c.getPatientId(), null, c.getId(), "蓝芩口服液饭前吃吗？", false));

        Map<String, Object> okAsk = aiHealthAgentService.ask(c.getPatientId(), "S1", c.getId(), "蓝芩口服液饭后吃吗？", true);
        assertEquals(false, okAsk.get("intercepted"));
        assertTrue(String.valueOf(okAsk.get("reply")).contains("仅供参考"));

        Map<String, Object> bound = aiHealthAgentService.ask(c.getPatientId(), "S1", c.getId(), "请直接帮我开药", true);
        assertEquals(true, bound.get("intercepted"));
        assertEquals("OUT_OF_BOUNDARY", bound.get("interceptCode"));

        Map<String, Object> er = aiHealthAgentService.ask(c.getPatientId(), "S1", c.getId(), "我突然大出血了怎么办", true);
        assertEquals(true, er.get("intercepted"));
        assertEquals("EMERGENCY_INTERCEPT", er.get("interceptCode"));

        // Exhaust 5 daily sessions
        aiHealthAgentService.ask(c.getPatientId(), "S2", c.getId(), "科普问题2", true);
        aiHealthAgentService.ask(c.getPatientId(), "S3", c.getId(), "科普问题3", true);
        aiHealthAgentService.ask(c.getPatientId(), "S4", c.getId(), "科普问题4", true);
        aiHealthAgentService.ask(c.getPatientId(), "S5", c.getId(), "科普问题5", true);
        BusinessException quotaEx = assertThrows(BusinessException.class,
                () -> aiHealthAgentService.ask(c.getPatientId(), "S6", c.getId(), "第6次会话", true));
        assertEquals("DAILY_QUOTA_EXCEEDED", quotaEx.getErrorCode());
    }
}
