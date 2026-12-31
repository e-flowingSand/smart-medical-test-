package com.smarthealth.service;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.AiConsultationLog;
import com.smarthealth.model.repo.AiConsultationLogRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TriageService {

    public static final String DISCLAIMER = "AI 导诊结果仅供参考，不能替代执业医师临床诊断，请以医生面诊/接诊结论为准。";
    public static final String EMERGENCY_ALERT = "请立即前往急诊或拨打 120";
    private static final List<String> EMERGENCY_KEYWORDS = List.of(
            "胸痛", "意识模糊", "大出血", "呼吸困难", "持续高热"
    );

    private final DeepSeekClient deepSeekClient;
    private final PrivacyCryptoService cryptoService;
    private final AiConsultationLogRepository aiLogRepository;
    private final AuditLogService auditLogService;

    public TriageService(DeepSeekClient deepSeekClient,
                         PrivacyCryptoService cryptoService,
                         AiConsultationLogRepository aiLogRepository,
                         AuditLogService auditLogService) {
        this.deepSeekClient = deepSeekClient;
        this.cryptoService = cryptoService;
        this.aiLogRepository = aiLogRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Map<String, Object> analyzeSymptoms(Long userId, String symptoms) {
        if (symptoms == null || symptoms.isBlank() || symptoms.length() > 500) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_SYMPTOMS", "请填写 1~500 字症状描述");
        }
        String scrubbed = cryptoService.scrubFreeText(symptoms.trim());
        String sessionId = "TRIAGE-" + UUID.randomUUID().toString().substring(0, 8);

        for (String kw : EMERGENCY_KEYWORDS) {
            if (scrubbed.contains(kw)) {
                saveLog(userId, sessionId, scrubbed, EMERGENCY_ALERT, true, "命中急诊高危词：" + kw, "hard-rule");
                auditLogService.record(userId, "PATIENT", "TRIAGE_EMERGENCY_BLOCK", "TRIAGE", sessionId,
                        "急诊高危关键词硬拦截：" + kw, "BLOCKED");
                Map<String, Object> res = new LinkedHashMap<>();
                res.put("sessionId", sessionId);
                res.put("emergency", true);
                res.put("allowBooking", false);
                res.put("matchedKeyword", kw);
                res.put("alertMessage", EMERGENCY_ALERT);
                res.put("recommendedDepartment", "急诊科");
                res.put("urgencyLevel", "CRITICAL");
                res.put("suggestedVisitTime", "立即前往医院急诊或拨打 120");
                res.put("disclaimer", DISCLAIMER);
                return res;
            }
        }

        String department = inferDepartment(scrubbed);
        String urgency = scrubbed.contains("发烧") || scrubbed.contains("发热") ? "MEDIUM" : "LOW";
        String visitTime = "MEDIUM".equals(urgency) ? "建议 24 小时内线上图文问诊或门诊就诊" : "建议 1~3 天内预约门诊/图文问诊";

        String aiDetail = deepSeekClient.chat(
                "你是医院智能导诊助手，仅做分诊建议，严禁下确诊结论或开具处方。请用简明中文给出推荐科室、紧迫程度和就诊准备建议。",
                "患者脱敏主诉：" + scrubbed + "；初步匹配科室：" + department
        ).orElse("初步建议优先挂【" + department + "】，就诊前请整理好症状持续时间、体温变化及过敏史。");

        saveLog(userId, sessionId, scrubbed, aiDetail, false, null, deepSeekClient.getModelName());
        auditLogService.record(userId, "PATIENT", "AI_TRIAGE", "TRIAGE", sessionId,
                "完成 AI 导诊，推荐科室=" + department, "SUCCESS");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("sessionId", sessionId);
        res.put("emergency", false);
        res.put("allowBooking", true);
        res.put("recommendedDepartment", department);
        res.put("urgencyLevel", urgency);
        res.put("suggestedVisitTime", visitTime);
        res.put("triageSummary", aiDetail);
        res.put("modelUsed", deepSeekClient.getModelName());
        res.put("disclaimer", DISCLAIMER);
        return res;
    }

    private String inferDepartment(String text) {
        if (text.contains("咳嗽") || text.contains("发烧") || text.contains("发热") || text.contains("嗓子") || text.contains("咽痛")) {
            return "呼吸内科";
        }
        if (text.contains("腹痛") || text.contains("腹泻") || text.contains("胃") || text.contains("反酸")) {
            return "消化内科";
        }
        if (text.contains("头痛") || text.contains("头晕") || text.contains("失眠")) {
            return "神经内科";
        }
        if (text.contains("皮疹") || text.contains("瘙痒") || text.contains("过敏")) {
            return "皮肤科";
        }
        return "全科医学科";
    }

    private void saveLog(Long userId, String sessionId, String prompt, String response,
                         boolean intercepted, String reason, String modelUsed) {
        AiConsultationLog log = new AiConsultationLog();
        log.setUserId(userId);
        log.setSessionId(sessionId);
        log.setScene("TRIAGE");
        log.setRoundNo(1);
        log.setMaskedPrompt(prompt);
        log.setAiResponse(response);
        log.setIntercepted(intercepted);
        log.setInterceptReason(reason);
        log.setDisclaimerAccepted(true);
        log.setModelUsed(modelUsed);
        aiLogRepository.save(log);
    }
}
