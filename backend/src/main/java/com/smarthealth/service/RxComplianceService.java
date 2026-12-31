package com.smarthealth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smarthealth.common.BusinessException;
import com.smarthealth.model.Drug;
import com.smarthealth.model.RxComplianceAudit;
import com.smarthealth.model.repo.DrugRepository;
import com.smarthealth.model.repo.RxComplianceAuditRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class RxComplianceService {

    private final DrugRepository drugRepository;
    private final RxComplianceAuditRepository auditRepository;
    private final DeepSeekClient deepSeekClient;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    public RxComplianceService(DrugRepository drugRepository,
                               RxComplianceAuditRepository auditRepository,
                               DeepSeekClient deepSeekClient,
                               AuditLogService auditLogService,
                               ObjectMapper objectMapper) {
        this.drugRepository = drugRepository;
        this.auditRepository = auditRepository;
        this.deepSeekClient = deepSeekClient;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Map<String, Object> auditPrescription(Long operatorId, String operatorRole, Long prescriptionId,
                                                 Long consultationId, String allergyHistory, String diagnosis,
                                                 List<PrescriptionService.RxItemInput> items) {
        if (items == null || items.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_ITEMS", "待审查处方药品列表不能为空");
        }
        List<Map<String, Object>> findings = new ArrayList<>();
        boolean hardBlocked = false;
        String riskLevel = "LOW";
        Map<String, List<String>> ingredientMap = new HashMap<>();
        String safeAllergy = allergyHistory == null ? "" : allergyHistory;

        for (PrescriptionService.RxItemInput item : items) {
            Drug drug = drugRepository.findByDrugCode(item.drugCode())
                    .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "DRUG_NOT_FOUND", "药品编码不存在：" + item.drugCode()));

            if (!drug.isOnlineTransferAllowed()) {
                hardBlocked = true;
                riskLevel = "HIGH";
                findings.add(Map.of(
                        "ruleCode", "RULE-RESTRICTED-DRUG",
                        "severity", "HIGH",
                        "drugCode", drug.getDrugCode(),
                        "drugName", drug.getDrugName(),
                        "message", "命中禁流转药品清单（" + drug.getCategory() + "），强制阻断线上流转，请线下院内处理"
                ));
            }
            if (item.dailyDose() > drug.getMaxDailyDose()) {
                riskLevel = "HIGH";
                findings.add(Map.of(
                        "ruleCode", "RULE-OVER-DAILY-DOSE",
                        "severity", "HIGH",
                        "drugCode", drug.getDrugCode(),
                        "drugName", drug.getDrugName(),
                        "message", "单日剂量（" + item.dailyDose() + "）超过说明书安全上限（" + drug.getMaxDailyDose() + "）"
                ));
            }
            if (drug.getAllergyTag() != null && !drug.getAllergyTag().isBlank() && safeAllergy.contains(drug.getAllergyTag())) {
                riskLevel = "HIGH";
                findings.add(Map.of(
                        "ruleCode", "RULE-ALLERGY-CONFLICT",
                        "severity", "HIGH",
                        "drugCode", drug.getDrugCode(),
                        "drugName", drug.getDrugName(),
                        "message", "与患者过敏史【" + drug.getAllergyTag() + "】冲突，存在严重过敏风险"
                ));
            }
            ingredientMap.computeIfAbsent(drug.getActiveIngredient(), k -> new ArrayList<>()).add(drug.getDrugName());
        }

        for (Map.Entry<String, List<String>> entry : ingredientMap.entrySet()) {
            if (entry.getValue().size() > 1) {
                riskLevel = "HIGH";
                findings.add(Map.of(
                        "ruleCode", "RULE-DUPLICATE-INGREDIENT",
                        "severity", "HIGH",
                        "ingredient", entry.getKey(),
                        "drugs", entry.getValue(),
                        "message", "存在重复活性成分【" + entry.getKey() + "】：涉及药品 " + String.join("、", entry.getValue())
                ));
            }
        }

        String aiComment = deepSeekClient.chat(
                "你是医院处方合理用药前置审查辅助助手。基于临床规则审查结果给出简明复核建议，严禁替医生或药师做最终决定。",
                "诊断：" + diagnosis + "；规则命中项数：" + findings.size() + "；高危阻断：" + hardBlocked
        ).orElse(findings.isEmpty()
                ? "规则引擎未检出禁流转、超剂量、重复成分或过敏史冲突，仍请医生与执业药师结合临床最终复核。"
                : "规则引擎已检出 " + findings.size() + " 项高风险隐患，请逐条核对并修正处方后再提交审方。");

        String findingsJson;
        try {
            findingsJson = objectMapper.writeValueAsString(findings);
        } catch (Exception e) {
            findingsJson = "[]";
        }

        RxComplianceAudit audit = new RxComplianceAudit();
        audit.setPrescriptionId(prescriptionId);
        audit.setConsultationId(consultationId);
        audit.setOperatorId(operatorId);
        audit.setOperatorRole(operatorRole);
        audit.setRiskLevel(riskLevel);
        audit.setHardBlocked(hardBlocked);
        audit.setFindingsJson(findingsJson);
        audit.setAiComment(aiComment);
        RxComplianceAudit saved = auditRepository.save(audit);

        auditLogService.record(operatorId, operatorRole, "RX_COMPLIANCE_AUDIT", "RX_AUDIT",
                String.valueOf(saved.getId()), "处方合规审查完成，riskLevel=" + riskLevel + ", hardBlocked=" + hardBlocked,
                hardBlocked ? "BLOCKED" : "SUCCESS");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("auditId", saved.getId());
        result.put("riskLevel", riskLevel);
        result.put("hardBlocked", hardBlocked);
        result.put("findings", findings);
        result.put("aiComment", aiComment);
        result.put("disclaimer", "合规审查结果由临床规则引擎与 AI 共同生成，最终处方与审方决策须由执业医师与执业药师人工确认。");
        return result;
    }

    public List<RxComplianceAudit> listByPrescription(Long prescriptionId) {
        return auditRepository.findByPrescriptionIdOrderByCreatedAtDesc(prescriptionId);
    }
}
