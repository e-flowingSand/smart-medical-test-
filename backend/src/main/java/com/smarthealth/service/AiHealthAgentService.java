package com.smarthealth.service;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.AiConsultationLog;
import com.smarthealth.model.Consultation;
import com.smarthealth.model.repo.AiConsultationLogRepository;
import com.smarthealth.model.repo.ConsultationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class AiHealthAgentService {

    public static final String DISCLAIMER = "仅供参考，以医生诊断为准。AI 健康咨询不替代临床诊断与处方开具。";
    private static final List<String> EMERGENCY_WORDS = List.of("胸痛", "意识模糊", "大出血", "呼吸困难", "持续高热");
    private static final List<String> OUT_OF_BOUNDARY_WORDS = List.of("帮我开药", "给我开处方", "直接开药", "给我确诊", "下个诊断");

    private final DeepSeekClient deepSeekClient;
    private final PrivacyCryptoService cryptoService;
    private final AiConsultationLogRepository logRepository;
    private final ConsultationRepository consultationRepository;
    private final AuditLogService auditLogService;
    private final int dailyFreeLimit;
    private final int maxRoundsPerSession;

    public AiHealthAgentService(DeepSeekClient deepSeekClient,
                                PrivacyCryptoService cryptoService,
                                AiConsultationLogRepository logRepository,
                                ConsultationRepository consultationRepository,
                                AuditLogService auditLogService,
                                @Value("${app.rules.ai-daily-free-limit:5}") int dailyFreeLimit,
                                @Value("${app.rules.ai-max-rounds-per-session:20}") int maxRoundsPerSession) {
        this.deepSeekClient = deepSeekClient;
        this.cryptoService = cryptoService;
        this.logRepository = logRepository;
        this.consultationRepository = consultationRepository;
        this.auditLogService = auditLogService;
        this.dailyFreeLimit = dailyFreeLimit;
        this.maxRoundsPerSession = maxRoundsPerSession;
    }

    @Transactional
    public Map<String, Object> ask(Long userId, String sessionId, Long consultationId, String question, boolean disclaimerAccepted) {
        if (!disclaimerAccepted) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "DISCLAIMER_REQUIRED", "请先勾选确认免责声明后再发起 AI 健康咨询");
        }
        if (question == null || question.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_QUESTION", "咨询内容不能为空");
        }
        String effectiveSession = (sessionId == null || sessionId.isBlank())
                ? "HC-" + UUID.randomUUID().toString().substring(0, 8)
                : sessionId.trim();

        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        List<AiConsultationLog> todayLogs = logRepository.findByUserIdAndSceneAndCreatedAtAfter(userId, "HEALTH_AGENT", startOfDay);
        Set<String> todaySessions = new HashSet<>();
        todayLogs.forEach(l -> todaySessions.add(l.getSessionId()));
        if (!todaySessions.contains(effectiveSession) && todaySessions.size() >= dailyFreeLimit) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "DAILY_QUOTA_EXCEEDED",
                    "今日免费 AI 健康咨询次数已达上限（" + dailyFreeLimit + " 次/天）");
        }
        long currentRounds = logRepository.countByUserIdAndSceneAndSessionId(userId, "HEALTH_AGENT", effectiveSession);
        if (currentRounds >= maxRoundsPerSession) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "SESSION_ROUND_EXCEEDED",
                    "单次连续对话已达上限（" + maxRoundsPerSession + " 轮），请预约人工医生问诊");
        }

        String scrubbedQuestion = cryptoService.scrubFreeText(question.trim());
        int nextRound = (int) currentRounds + 1;

        for (String kw : EMERGENCY_WORDS) {
            if (scrubbedQuestion.contains(kw)) {
                String reply = "检测到高危急诊症状【" + kw + "】，请立即前往急诊或拨打 120，切勿依赖线上 AI 咨询！\n" + DISCLAIMER;
                saveLog(userId, consultationId, effectiveSession, nextRound, scrubbedQuestion, reply, true, "急诊拦截：" + kw, "hard-rule");
                return buildResponse(effectiveSession, nextRound, todaySessions.size() + (todaySessions.contains(effectiveSession) ? 0 : 1),
                        true, "EMERGENCY_INTERCEPT", reply, "hard-rule");
            }
        }
        for (String kw : OUT_OF_BOUNDARY_WORDS) {
            if (scrubbedQuestion.contains(kw)) {
                String reply = "AI 健康咨询仅提供疾病科普、用药注意事项与随访生活方式建议，不能替代执业医师下达确诊结论或开具处方，请前往「预约挂号」联系人工医生。\n" + DISCLAIMER;
                saveLog(userId, consultationId, effectiveSession, nextRound, scrubbedQuestion, reply, true, "越界诊疗拦截：" + kw, "hard-rule");
                return buildResponse(effectiveSession, nextRound, todaySessions.size() + (todaySessions.contains(effectiveSession) ? 0 : 1),
                        true, "OUT_OF_BOUNDARY", reply, "hard-rule");
            }
        }

        String context = buildMaskedContext(userId, consultationId);
        String prompt = (context.isBlank() ? "" : "【脱敏病历摘要】" + context + "\n") + "【患者提问】" + scrubbedQuestion;
        String aiBody = deepSeekClient.chat(
                "你是医院合规 AI 健康随访助手。只能做用药注意事项、科普解释与生活方式随访建议，严禁下诊断或开药。回答须简明、克制。",
                prompt
        ).orElse("【用药与随访参考】请严格遵医嘱按时按量服药，切勿自行增减药量或停药；服药期间注意观察体温、皮疹及胃肠道反应，若症状持续超过 3 天或加重请及时复诊。");

        String finalReply = aiBody.contains("仅供参考") ? aiBody : aiBody + "\n\n【免责声明】" + DISCLAIMER;
        String modelUsed = deepSeekClient.getModelName();
        saveLog(userId, consultationId, effectiveSession, nextRound, prompt, finalReply, false, null, modelUsed);
        int usedSessions = todaySessions.contains(effectiveSession) ? todaySessions.size() : todaySessions.size() + 1;
        return buildResponse(effectiveSession, nextRound, usedSessions, false, null, finalReply, modelUsed);
    }

    public List<AiConsultationLog> history(Long userId) {
        return logRepository.findByUserIdAndSceneOrderByCreatedAtDesc(userId, "HEALTH_AGENT");
    }

    private String buildMaskedContext(Long userId, Long consultationId) {
        if (consultationId == null) {
            return "";
        }
        return consultationRepository.findById(consultationId)
                .filter(c -> c.getPatientId().equals(userId))
                .map(Consultation::getPreTriageSummary)
                .map(cryptoService::scrubFreeText)
                .orElse("");
    }

    private void saveLog(Long userId, Long consultationId, String sessionId, int round, String prompt,
                         String reply, boolean intercepted, String reason, String modelUsed) {
        AiConsultationLog log = new AiConsultationLog();
        log.setUserId(userId);
        log.setConsultationId(consultationId);
        log.setSessionId(sessionId);
        log.setScene("HEALTH_AGENT");
        log.setRoundNo(round);
        log.setMaskedPrompt(prompt);
        log.setAiResponse(reply);
        log.setIntercepted(intercepted);
        log.setInterceptReason(reason);
        log.setDisclaimerAccepted(true);
        log.setModelUsed(modelUsed);
        logRepository.save(log);
        auditLogService.record(userId, "PATIENT", intercepted ? "AI_HEALTH_INTERCEPTED" : "AI_HEALTH_CONSULT",
                "AI_AGENT", sessionId, intercepted ? "健康咨询触发安全护栏：" + reason : "完成第 " + round + " 轮脱敏健康咨询",
                intercepted ? "BLOCKED" : "SUCCESS");
    }

    private Map<String, Object> buildResponse(String sessionId, int round, int usedSessions, boolean intercepted,
                                              String interceptCode, String reply, String modelUsed) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("sessionId", sessionId);
        res.put("roundNo", round);
        res.put("remainingRounds", Math.max(0, maxRoundsPerSession - round));
        res.put("remainingDailySessions", Math.max(0, dailyFreeLimit - usedSessions));
        res.put("intercepted", intercepted);
        res.put("interceptCode", interceptCode);
        res.put("reply", reply);
        res.put("modelUsed", modelUsed);
        res.put("disclaimer", DISCLAIMER);
        return res;
    }
}
