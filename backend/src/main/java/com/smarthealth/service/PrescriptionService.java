package com.smarthealth.service;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.*;
import com.smarthealth.model.repo.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PrescriptionService {

    public record RxItemInput(String drugCode, String dosage, int dailyDose, String frequency, int days, int quantity) {}

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionItemRepository itemRepository;
    private final PrescriptionVerificationRepository verificationRepository;
    private final ConsultationRepository consultationRepository;
    private final DrugRepository drugRepository;
    private final UserRepository userRepository;
    private final PrivacyCryptoService cryptoService;
    private final AuditLogService auditLogService;
    private final String rxSignSecret;
    private final int rxValidHours;

    public PrescriptionService(PrescriptionRepository prescriptionRepository,
                               PrescriptionItemRepository itemRepository,
                               PrescriptionVerificationRepository verificationRepository,
                               ConsultationRepository consultationRepository,
                               DrugRepository drugRepository,
                               UserRepository userRepository,
                               PrivacyCryptoService cryptoService,
                               AuditLogService auditLogService,
                               @Value("${app.security.rx-sign-secret:}") String rxSignSecret,
                               @Value("${app.rules.rx-valid-hours:72}") int rxValidHours) {
        this.prescriptionRepository = prescriptionRepository;
        this.itemRepository = itemRepository;
        this.verificationRepository = verificationRepository;
        this.consultationRepository = consultationRepository;
        this.drugRepository = drugRepository;
        this.userRepository = userRepository;
        this.cryptoService = cryptoService;
        this.auditLogService = auditLogService;
        this.rxSignSecret = (rxSignSecret == null || rxSignSecret.isBlank())
                ? "LocalDevRxSignSecret_ChangeEnv"
                : rxSignSecret;
        this.rxValidHours = rxValidHours;
    }

    @Transactional
    public Map<String, Object> createPrescription(Long doctorId, Long consultationId, String diagnosis,
                                                  boolean doctorConfirmed, List<RxItemInput> items) {
        if (!doctorConfirmed) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "DOCTOR_CONFIRM_REQUIRED",
                    "AI 仅做辅助，必须由执业医师人工确认后方可开具电子处方");
        }
        if (diagnosis == null || diagnosis.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_DIAGNOSIS", "临床诊断不能为空");
        }
        if (items == null || items.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_ITEMS", "电子处方至少包含一种药品");
        }
        Consultation c = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CONSULTATION_NOT_FOUND", "问诊单不存在"));
        if (!c.getDoctorId().equals(doctorId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅接诊医生本人可为该问诊单开方");
        }
        if (!"IN_PROGRESS".equals(c.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "仅接诊中的问诊单可开具电子处方");
        }

        List<Drug> resolvedDrugs = validateAndLoadDrugs(doctorId, items);

        Prescription rx = new Prescription();
        rx.setRxNo("RX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        rx.setConsultationId(consultationId);
        rx.setPatientId(c.getPatientId());
        rx.setDoctorId(doctorId);
        rx.setDiagnosis(diagnosis.trim());
        rx.setDoctorConfirmed(true);
        rx.setDoctorSignature(cryptoService.hmacSha256Hex(rx.getRxNo() + "|" + doctorId + "|" + diagnosis.trim(), rxSignSecret));
        rx.setStatus("PENDING_PHARMACIST");
        Prescription saved = prescriptionRepository.save(rx);

        List<PrescriptionItem> savedItems = saveItems(saved.getId(), items, resolvedDrugs);
        auditLogService.record(doctorId, "DOCTOR", "CREATE_PRESCRIPTION", "PRESCRIPTION", saved.getRxNo(),
                "医师确认开具电子处方，已提交执业药师审方", "SUCCESS");
        return buildPrescriptionDto(saved, savedItems, false);
    }

    @Transactional
    public Map<String, Object> resubmitAfterReject(Long doctorId, Long prescriptionId, String diagnosis,
                                                   boolean doctorConfirmed, List<RxItemInput> items) {
        if (!doctorConfirmed) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "DOCTOR_CONFIRM_REQUIRED", "修改重提须由医师再次确认");
        }
        Prescription rx = getPrescription(prescriptionId);
        if (!rx.getDoctorId().equals(doctorId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅原开方医生可修改重提");
        }
        if (!"PHARMACIST_REJECTED".equals(rx.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "仅药师驳回的处方允许修改重提");
        }
        List<Drug> resolvedDrugs = validateAndLoadDrugs(doctorId, items);
        rx.setDiagnosis(diagnosis.trim());
        rx.setDoctorSignature(cryptoService.hmacSha256Hex(rx.getRxNo() + "|" + doctorId + "|" + diagnosis.trim(), rxSignSecret));
        rx.setStatus("PENDING_PHARMACIST");
        rx.setPharmacistComment(null);
        Prescription saved = prescriptionRepository.save(rx);

        itemRepository.deleteAll(itemRepository.findByPrescriptionId(saved.getId()));
        List<PrescriptionItem> savedItems = saveItems(saved.getId(), items, resolvedDrugs);
        auditLogService.record(doctorId, "DOCTOR", "RESUBMIT_PRESCRIPTION", "PRESCRIPTION", saved.getRxNo(),
                "医生根据药师意见修改并重新提交审方", "SUCCESS");
        return buildPrescriptionDto(saved, savedItems, false);
    }

    @Transactional
    public Map<String, Object> pharmacistReview(Long pharmacistId, Long prescriptionId, boolean approved, String comment) {
        Prescription rx = getPrescription(prescriptionId);
        if (!"PENDING_PHARMACIST".equals(rx.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "仅待药师审核状态的处方可执行审方");
        }
        rx.setPharmacistId(pharmacistId);
        rx.setPharmacistReviewedAt(LocalDateTime.now());
        if (!approved) {
            if (comment == null || comment.isBlank()) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_REJECT_REASON", "药师驳回处方必须填写审方理由");
            }
            rx.setStatus("PHARMACIST_REJECTED");
            rx.setPharmacistComment(comment.trim());
            Prescription saved = prescriptionRepository.save(rx);
            auditLogService.record(pharmacistId, "PHARMACIST", "PHARMACIST_REJECT_RX", "PRESCRIPTION",
                    saved.getRxNo(), "药师驳回处方：" + comment.trim(), "REJECTED");
            return buildPrescriptionDto(saved, itemRepository.findByPrescriptionId(saved.getId()), false);
        }

        String rxCode = "RXC-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(rxValidHours);
        String signaturePayload = rx.getRxNo() + "|" + rxCode + "|" + rx.getDoctorSignature() + "|" + pharmacistId + "|" + expiresAt;
        rx.setStatus("APPROVED");
        rx.setPharmacistComment(comment == null || comment.isBlank() ? "执业药师审核通过，准予流转" : comment.trim());
        rx.setRxCode(rxCode);
        rx.setRxSignature(cryptoService.hmacSha256Hex(signaturePayload, rxSignSecret));
        rx.setWatermarkText("城市综合医院互联网诊疗·电子处方防伪水印·" + rx.getRxNo());
        rx.setExpiresAt(expiresAt);
        Prescription saved = prescriptionRepository.save(rx);

        auditLogService.record(pharmacistId, "PHARMACIST", "PHARMACIST_APPROVE_RX", "PRESCRIPTION",
                saved.getRxNo(), "药师审方通过并签发一号一码电子处方码：" + rxCode, "SUCCESS");
        return buildPrescriptionDto(saved, itemRepository.findByPrescriptionId(saved.getId()), true);
    }

    @Transactional
    public Map<String, Object> verifyAndDispense(Long pharmacyStaffId, String rxCode, String rxSignature,
                                                 List<String> submittedTraceCodes) {
        String traceJoined = submittedTraceCodes == null ? "" : String.join(",", submittedTraceCodes);
        if (rxCode == null || rxCode.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_RX_CODE", "请扫描或输入电子处方码");
        }
        Optional<Prescription> rxOpt = prescriptionRepository.findByRxCode(rxCode.trim());
        if (rxOpt.isEmpty()) {
            saveVerification(null, rxCode.trim(), pharmacyStaffId, false, "RX_NOT_FOUND", traceJoined);
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "RX_NOT_FOUND", "处方码不存在或伪造，拒绝发药");
        }
        Prescription rx = rxOpt.get();
        if (rxSignature == null || !rxSignature.equals(rx.getRxSignature())) {
            saveVerification(rx.getId(), rxCode.trim(), pharmacyStaffId, false, "INVALID_SIGNATURE", traceJoined);
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_SIGNATURE", "数字签名校验失败，疑似伪造处方，标红报警！");
        }
        if ("DISPENSED".equals(rx.getStatus())) {
            saveVerification(rx.getId(), rxCode.trim(), pharmacyStaffId, false, "ALREADY_DISPENSED", traceJoined);
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "ALREADY_DISPENSED", "该电子处方已完成核销取药，禁止重复发药！");
        }
        if ("VOID".equals(rx.getStatus())) {
            saveVerification(rx.getId(), rxCode.trim(), pharmacyStaffId, false, "VOID", traceJoined);
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "VOID", "处方已作废，不可验真发药");
        }
        if (!"APPROVED".equals(rx.getStatus())) {
            saveVerification(rx.getId(), rxCode.trim(), pharmacyStaffId, false, "NOT_APPROVED", traceJoined);
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "NOT_APPROVED", "处方尚未通过执业药师审核，禁止发药");
        }
        if (rx.getExpiresAt() != null && LocalDateTime.now().isAfter(rx.getExpiresAt())) {
            rx.setStatus("EXPIRED");
            prescriptionRepository.save(rx);
            saveVerification(rx.getId(), rxCode.trim(), pharmacyStaffId, false, "EXPIRED", traceJoined);
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "EXPIRED", "电子处方已超过 72 小时有效期并作废");
        }

        List<PrescriptionItem> items = itemRepository.findByPrescriptionId(rx.getId());
        List<String> expectedCodes = items.stream().map(PrescriptionItem::getExpectedTraceCode).sorted().toList();
        List<String> actualCodes = submittedTraceCodes == null ? List.of() :
                submittedTraceCodes.stream().map(String::trim).sorted().toList();
        if (!expectedCodes.equals(actualCodes)) {
            saveVerification(rx.getId(), rxCode.trim(), pharmacyStaffId, false, "TRACE_CODE_MISMATCH", traceJoined);
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "TRACE_CODE_MISMATCH",
                    "药品追溯码与电子处方明细逐项比对不一致，标红报警并拒绝发药！");
        }

        rx.setStatus("DISPENSED");
        rx.setDispensedAt(LocalDateTime.now());
        prescriptionRepository.save(rx);
        PrescriptionVerification record = saveVerification(rx.getId(), rxCode.trim(), pharmacyStaffId, true, null, traceJoined);
        auditLogService.record(pharmacyStaffId, "PHARMACY_STAFF", "DISPENSE_RX", "PRESCRIPTION",
                rx.getRxNo(), "扫码验真与追溯码核对通过，完成核销取药", "SUCCESS");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("verifiedPassed", true);
        result.put("verificationId", record.getId());
        result.put("rxNo", rx.getRxNo());
        result.put("rxCode", rx.getRxCode());
        result.put("status", rx.getStatus());
        result.put("dispensedAt", rx.getDispensedAt());
        result.put("items", items);
        return result;
    }

    public List<Map<String, Object>> listForPatient(Long patientId) {
        return prescriptionRepository.findByPatientIdOrderByCreatedAtDesc(patientId).stream()
                .map(rx -> buildPrescriptionDto(rx, itemRepository.findByPrescriptionId(rx.getId()),
                        "APPROVED".equals(rx.getStatus()) || "DISPENSED".equals(rx.getStatus())))
                .toList();
    }

    public Map<String, Object> getForPatient(Long patientId, Long prescriptionId) {
        Prescription rx = getPrescription(prescriptionId);
        if (!rx.getPatientId().equals(patientId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权查看他人电子处方");
        }
        boolean exposeCode = "APPROVED".equals(rx.getStatus()) || "DISPENSED".equals(rx.getStatus());
        return buildPrescriptionDto(rx, itemRepository.findByPrescriptionId(rx.getId()), exposeCode);
    }

    public List<Map<String, Object>> listByDoctor(Long doctorId) {
        return prescriptionRepository.findByDoctorIdOrderByCreatedAtDesc(doctorId).stream()
                .map(rx -> buildPrescriptionDto(rx, itemRepository.findByPrescriptionId(rx.getId()), false))
                .toList();
    }

    public List<Map<String, Object>> listPendingForPharmacist() {
        return prescriptionRepository.findByStatusOrderByCreatedAtDesc("PENDING_PHARMACIST").stream()
                .map(rx -> buildPrescriptionDto(rx, itemRepository.findByPrescriptionId(rx.getId()), false))
                .toList();
    }

    public List<PrescriptionVerification> listVerifications() {
        return verificationRepository.findAllByOrderByVerifiedAtDesc();
    }

    private List<Drug> validateAndLoadDrugs(Long doctorId, List<RxItemInput> items) {
        List<Drug> drugs = new ArrayList<>();
        for (RxItemInput input : items) {
            Drug drug = drugRepository.findByDrugCode(input.drugCode())
                    .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "DRUG_NOT_FOUND", "药品编码不存在：" + input.drugCode()));
            if (!drug.isOnlineTransferAllowed()) {
                auditLogService.record(doctorId, "DOCTOR", "RESTRICTED_DRUG_BLOCKED", "DRUG", drug.getDrugCode(),
                        "拦截禁流转药品线上开方：" + drug.getDrugName() + "(" + drug.getCategory() + ")", "BLOCKED");
                throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "RESTRICTED_DRUG",
                        "禁流转药品【" + drug.getDrugName() + "（" + drug.getCategory() + "）】不允许线上流转，仅允许医院现场处理");
            }
            drugs.add(drug);
        }
        return drugs;
    }

    private List<PrescriptionItem> saveItems(Long rxId, List<RxItemInput> inputs, List<Drug> drugs) {
        List<PrescriptionItem> saved = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            RxItemInput in = inputs.get(i);
            Drug drug = drugs.get(i);
            PrescriptionItem item = new PrescriptionItem();
            item.setPrescriptionId(rxId);
            item.setDrugCode(drug.getDrugCode());
            item.setDrugName(drug.getDrugName());
            item.setSpecification(drug.getSpecification());
            item.setDosage(in.dosage() == null || in.dosage().isBlank() ? "遵医嘱" : in.dosage());
            item.setDailyDose(Math.max(1, in.dailyDose()));
            item.setFrequency(in.frequency() == null || in.frequency().isBlank() ? "每日3次" : in.frequency());
            item.setDays(Math.max(1, in.days()));
            item.setQuantity(Math.max(1, in.quantity()));
            item.setExpectedTraceCode("TRC-" + drug.getDrugCode() + "-" + String.format("%04d", rxId));
            saved.add(itemRepository.save(item));
        }
        return saved;
    }

    private PrescriptionVerification saveVerification(Long rxId, String rxCode, Long staffId,
                                                      boolean passed, String failureReason, String traceCodes) {
        PrescriptionVerification v = new PrescriptionVerification();
        v.setPrescriptionId(rxId);
        v.setRxCode(rxCode);
        v.setPharmacyStaffId(staffId);
        v.setVerifiedPassed(passed);
        v.setFailureReason(failureReason);
        v.setSubmittedTraceCodes(traceCodes);
        if (!passed) {
            auditLogService.record(staffId, "PHARMACY_STAFF", "VERIFY_RX_FAILED", "PRESCRIPTION",
                    rxCode, "处方扫码验真报警，原因=" + failureReason, "BLOCKED");
        }
        return verificationRepository.save(v);
    }

    private Map<String, Object> buildPrescriptionDto(Prescription rx, List<PrescriptionItem> items, boolean exposeCode) {
        User patient = userRepository.findById(rx.getPatientId()).orElse(null);
        User doctor = userRepository.findById(rx.getDoctorId()).orElse(null);
        User pharmacist = rx.getPharmacistId() == null ? null : userRepository.findById(rx.getPharmacistId()).orElse(null);

        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", rx.getId());
        dto.put("rxNo", rx.getRxNo());
        dto.put("consultationId", rx.getConsultationId());
        dto.put("hospitalName", "城市综合医院互联网诊疗中心");
        dto.put("patientNameMasked", patient == null ? "*" : patient.getRealNameMasked());
        dto.put("patientIdCardMasked", patient == null ? "****" : patient.getIdCardMasked());
        dto.put("doctorName", doctor == null ? "执业医师" : doctor.getRealNameMasked());
        dto.put("pharmacistName", pharmacist == null ? null : pharmacist.getRealNameMasked());
        dto.put("diagnosis", rx.getDiagnosis());
        dto.put("doctorConfirmed", rx.isDoctorConfirmed());
        dto.put("status", rx.getStatus());
        dto.put("pharmacistComment", rx.getPharmacistComment());
        dto.put("pharmacistReviewedAt", rx.getPharmacistReviewedAt());
        dto.put("expiresAt", rx.getExpiresAt());
        dto.put("dispensedAt", rx.getDispensedAt());
        dto.put("createdAt", rx.getCreatedAt());
        if (exposeCode) {
            dto.put("rxCode", rx.getRxCode());
            dto.put("rxSignature", rx.getRxSignature());
            dto.put("watermarkText", rx.getWatermarkText());
        }
        dto.put("items", items.stream().map(it -> Map.of(
                "drugCode", it.getDrugCode(),
                "drugName", it.getDrugName(),
                "specification", it.getSpecification(),
                "dosage", it.getDosage(),
                "dailyDose", it.getDailyDose(),
                "frequency", it.getFrequency(),
                "days", it.getDays(),
                "quantity", it.getQuantity(),
                "expectedTraceCode", it.getExpectedTraceCode()
        )).collect(Collectors.toList()));
        return dto;
    }

    private Prescription getPrescription(Long id) {
        return prescriptionRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "RX_NOT_FOUND", "电子处方不存在"));
    }
}
