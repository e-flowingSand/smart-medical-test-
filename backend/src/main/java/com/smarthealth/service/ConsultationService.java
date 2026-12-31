package com.smarthealth.service;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.Appointment;
import com.smarthealth.model.Consultation;
import com.smarthealth.model.ConsultationMessage;
import com.smarthealth.model.User;
import com.smarthealth.model.repo.AppointmentRepository;
import com.smarthealth.model.repo.ConsultationMessageRepository;
import com.smarthealth.model.repo.ConsultationRepository;
import com.smarthealth.model.repo.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ConsultationService {

    private final ConsultationRepository consultationRepository;
    private final ConsultationMessageRepository messageRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final PrivacyCryptoService cryptoService;
    private final AuditLogService auditLogService;

    public ConsultationService(ConsultationRepository consultationRepository,
                               ConsultationMessageRepository messageRepository,
                               AppointmentRepository appointmentRepository,
                               UserRepository userRepository,
                               PrivacyCryptoService cryptoService,
                               AuditLogService auditLogService) {
        this.consultationRepository = consultationRepository;
        this.messageRepository = messageRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.cryptoService = cryptoService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Consultation createConsultation(Long patientId, Long appointmentId, String chiefComplaint,
                                           String medicalHistory, String allergyHistory, String attachmentUrls) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "患者不存在"));
        if (!patient.isVerified()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "UNVERIFIED_PATIENT", "未通过实名白名单校验禁止发起问诊");
        }
        Appointment appt = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "APPOINTMENT_NOT_FOUND", "挂号单不存在"));
        if (!appt.getPatientId().equals(patientId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权使用他人挂号单发起问诊");
        }
        if (!"PAID".equals(appt.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "UNPAID_APPOINTMENT", "仅已支付挂号单可发起图文问诊");
        }
        if (consultationRepository.findByAppointmentId(appointmentId).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, "DUPLICATE_CONSULTATION", "该挂号单已发起问诊");
        }
        if (chiefComplaint == null || chiefComplaint.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_COMPLAINT", "主诉不能为空");
        }

        String safeComplaint = cryptoService.scrubFreeText(chiefComplaint.trim());
        String safeHistory = cryptoService.scrubFreeText(medicalHistory == null ? "无特殊既往史" : medicalHistory.trim());
        String safeAllergy = cryptoService.scrubFreeText(allergyHistory == null ? "否认药物过敏史" : allergyHistory.trim());

        Consultation c = new Consultation();
        c.setAppointmentId(appointmentId);
        c.setPatientId(patientId);
        c.setDoctorId(appt.getDoctorId());
        c.setChiefComplaint(safeComplaint);
        c.setMedicalHistory(safeHistory);
        c.setAllergyHistory(safeAllergy);
        c.setAttachmentUrls(attachmentUrls);
        c.setPreTriageSummary("【预问诊摘要】主诉：" + safeComplaint + "；既往史：" + safeHistory + "；过敏史：" + safeAllergy);
        c.setStatus("WAITING_DOCTOR");
        Consultation saved = consultationRepository.save(c);

        appendMessageInternal(saved.getId(), patientId, "PATIENT", "患者发起问诊：" + safeComplaint);
        auditLogService.record(patientId, "PATIENT", "CREATE_CONSULTATION", "CONSULTATION",
                String.valueOf(saved.getId()), "发起图文问诊并生成预问诊摘要", "SUCCESS");
        return saved;
    }

    @Transactional
    public Consultation doctorAccept(Long doctorId, Long consultationId) {
        Consultation c = getDoctorOwned(doctorId, consultationId);
        if (!"WAITING_DOCTOR".equals(c.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "当前状态不可接诊：" + c.getStatus());
        }
        c.setStatus("IN_PROGRESS");
        c.setUpdatedAt(LocalDateTime.now());
        Consultation saved = consultationRepository.save(c);
        auditLogService.record(doctorId, "DOCTOR", "DOCTOR_ACCEPT", "CONSULTATION",
                String.valueOf(consultationId), "医生接诊成功", "SUCCESS");
        return saved;
    }

    @Transactional
    public ConsultationMessage sendMessage(Long userId, String role, Long consultationId, String content) {
        Consultation c = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CONSULTATION_NOT_FOUND", "问诊单不存在"));
        if (!c.getPatientId().equals(userId) && !c.getDoctorId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权参与他人问诊沟通");
        }
        if (content == null || content.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_MESSAGE", "消息内容不能为空");
        }
        return appendMessageInternal(consultationId, userId, role, cryptoService.scrubFreeText(content.trim()));
    }

    @Transactional
    public Consultation doctorComplete(Long doctorId, Long consultationId, String conclusion) {
        Consultation c = getDoctorOwned(doctorId, consultationId);
        if (!"IN_PROGRESS".equals(c.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "仅接诊中问诊单可结诊");
        }
        c.setClinicalConclusion(conclusion == null || conclusion.isBlank() ? "已完成线上问诊，详见问诊记录" : conclusion.trim());
        c.setStatus("COMPLETED");
        c.setUpdatedAt(LocalDateTime.now());
        Consultation saved = consultationRepository.save(c);
        auditLogService.record(doctorId, "DOCTOR", "DOCTOR_COMPLETE", "CONSULTATION",
                String.valueOf(consultationId), "医生结诊并生成正式问诊记录", "SUCCESS");
        return saved;
    }

    @Transactional
    public Consultation doctorRejectOrTransfer(Long doctorId, Long consultationId, String targetStatus, String reason) {
        Consultation c = getDoctorOwned(doctorId, consultationId);
        if (!"REJECTED".equals(targetStatus) && !"TRANSFERRED_OFFLINE".equals(targetStatus)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_TARGET_STATUS", "仅支持 REJECTED 或 TRANSFERRED_OFFLINE");
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_REASON", "拒诊或线下转诊必须填写原因并留痕");
        }
        if (!"WAITING_DOCTOR".equals(c.getStatus()) && !"IN_PROGRESS".equals(c.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "当前状态不可拒诊/转诊");
        }
        c.setStatus(targetStatus);
        c.setRejectReason(reason.trim());
        c.setUpdatedAt(LocalDateTime.now());
        Consultation saved = consultationRepository.save(c);
        auditLogService.record(doctorId, "DOCTOR", "DOCTOR_" + targetStatus, "CONSULTATION",
                String.valueOf(consultationId), "医生处置原因：" + reason.trim(), "SUCCESS");
        return saved;
    }

    public List<Consultation> listByPatient(Long patientId) {
        return consultationRepository.findByPatientIdOrderByCreatedAtDesc(patientId);
    }

    public List<Consultation> listByDoctor(Long doctorId) {
        return consultationRepository.findByDoctorIdOrderByCreatedAtDesc(doctorId);
    }

    public List<ConsultationMessage> listMessages(Long consultationId) {
        return messageRepository.findByConsultationIdOrderByCreatedAtAsc(consultationId);
    }

    private Consultation getDoctorOwned(Long doctorId, Long consultationId) {
        Consultation c = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CONSULTATION_NOT_FOUND", "问诊单不存在"));
        if (!c.getDoctorId().equals(doctorId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅接诊医生本人可操作该问诊单");
        }
        return c;
    }

    private ConsultationMessage appendMessageInternal(Long consultationId, Long senderId, String role, String content) {
        ConsultationMessage msg = new ConsultationMessage();
        msg.setConsultationId(consultationId);
        msg.setSenderId(senderId);
        msg.setSenderRole(role);
        msg.setContent(content);
        return messageRepository.save(msg);
    }
}
