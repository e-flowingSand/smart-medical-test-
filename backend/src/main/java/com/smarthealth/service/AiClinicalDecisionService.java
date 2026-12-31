package com.smarthealth.service;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.AiConsultationLog;
import com.smarthealth.model.Consultation;
import com.smarthealth.model.ConsultationMessage;
import com.smarthealth.model.repo.AiConsultationLogRepository;
import com.smarthealth.model.repo.ConsultationMessageRepository;
import com.smarthealth.model.repo.ConsultationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiClinicalDecisionService {

    public static final String DISCLAIMER = "AI 辅助诊疗建议仅作临床参考，未经执业医师人工确认严禁写入正式病历或处方。";

    private final ConsultationRepository consultationRepository;
    private final ConsultationMessageRepository messageRepository;
    private final AiConsultationLogRepository aiLogRepository;
    private final DeepSeekClient deepSeekClient;
    private final PrivacyCryptoService cryptoService;
    private final AuditLogService auditLogService;

    public AiClinicalDecisionService(ConsultationRepository consultationRepository,
                                     ConsultationMessageRepository messageRepository,
                                     AiConsultationLogRepository aiLogRepository,
                                     DeepSeekClient deepSeekClient,
                                     PrivacyCryptoService cryptoService,
                                     AuditLogService auditLogService) {
        this.consultationRepository = consultationRepository;
        this.messageRepository = messageRepository;
        this.aiLogRepository = aiLogRepository;
        this.deepSeekClient = deepSeekClient;
        this.cryptoService = cryptoService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Map<String, Object> generateDecisionDraft(Long doctorId, Long consultationId) {
        Consultation c = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CONSULTATION_NOT_FOUND", "问诊单不存在"));
        if (!c.getDoctorId().equals(doctorId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅接诊医生本人可触发 AI 辅助诊疗决策");
        }

        List<ConsultationMessage> msgs = messageRepository.findByConsultationIdOrderByCreatedAtAsc(consultationId);
        String msgDigest = msgs.stream()
                .map(m -> "[MSG#" + m.getId() + " " + m.getSenderRole() + "] " + cryptoService.scrubFreeText(m.getContent()))
                .reduce((a, b) -> a + "\n" + b)
                .orElse("无补充沟通记录");

        String maskedPrompt = "主诉：" + cryptoService.scrubFreeText(c.getChiefComplaint())
                + "\n既往史：" + cryptoService.scrubFreeText(c.getMedicalHistory())
                + "\n过敏史：" + cryptoService.scrubFreeText(c.getAllergyHistory())
                + "\n医患对话：\n" + msgDigest;

        String aiSummary = deepSeekClient.chat(
                "你是医院临床辅助决策助手，面向执业医生。请基于脱敏病史与医患对话输出结构化病历摘要与鉴别诊断参考，并注明依据来源，严禁自动开处方。",
                maskedPrompt
        ).orElse("结构化病历摘要：患者主诉【" + c.getChiefComplaint() + "】，既往史【" + c.getMedicalHistory()
                + "】，过敏史【" + c.getAllergyHistory() + "】。建议结合血常规/体征进一步鉴别诊断。");

        List<String> evidenceSources = List.of(
                "主诉摘录：" + c.getChiefComplaint(),
                "过敏史核对：" + c.getAllergyHistory(),
                "对话留痕条数：" + msgs.size() + " 条"
        );

        AiConsultationLog log = new AiConsultationLog();
        log.setUserId(doctorId);
        log.setConsultationId(consultationId);
        log.setSessionId("CDSS-" + consultationId);
        log.setScene("CLINICAL_DECISION");
        log.setRoundNo(1);
        log.setMaskedPrompt(maskedPrompt);
        log.setAiResponse(aiSummary);
        log.setIntercepted(false);
        log.setDisclaimerAccepted(true);
        log.setModelUsed(deepSeekClient.getModelName());
        aiLogRepository.save(log);

        auditLogService.record(doctorId, "DOCTOR", "AI_CLINICAL_DECISION", "CONSULTATION",
                String.valueOf(consultationId), "生成带依据来源的 AI 辅助病历草稿（未写入处方）", "SUCCESS");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("consultationId", consultationId);
        result.put("confirmedByDoctor", false);
        result.put("writtenToPrescription", false);
        result.put("structuredRecord", Map.of(
                "chiefComplaint", c.getChiefComplaint(),
                "medicalHistory", c.getMedicalHistory(),
                "allergyHistory", c.getAllergyHistory(),
                "aiNarrativeSummary", aiSummary
        ));
        result.put("diagnosticSuggestions", List.of(
                Map.of("candidate", inferCandidate(c.getChiefComplaint()), "evidenceSources", evidenceSources)
        ));
        result.put("evidenceSources", evidenceSources);
        result.put("modelUsed", deepSeekClient.getModelName());
        result.put("disclaimer", DISCLAIMER);
        return result;
    }

    private String inferCandidate(String complaint) {
        if (complaint.contains("咳嗽") || complaint.contains("发烧") || complaint.contains("咽痛")) {
            return "急性上呼吸道感染待排（需医师结合查体确认）";
        }
        if (complaint.contains("腹痛") || complaint.contains("腹泻")) {
            return "急性胃肠炎待排（需医师结合体征确认）";
        }
        return "待执业医师综合评估后明确临床诊断";
    }
}
