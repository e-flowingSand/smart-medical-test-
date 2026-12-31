# Tasks: 006-ai-clinical-decision

- [x] T001 [US1] 实现 `AiDecisionService`（脱敏对话提取、DeepSeek 结构化提示词、依据来源标注、降级兜底、留痕落库，零写入处方表）
- [x] T002 [P] [US1] 编写 `AiDecisionServiceTest.java`（验证依据来源存在、脱敏生效、不写处方表、非接诊医生越权拦截、降级输出）
- [x] T003 [P] [US1] 在医生端 `DoctorWorkbenchView.vue` 集成「AI 辅助病历与诊断建议」抽屉与「仅作辅助、人工核对后采纳」交互

## Convergence Check
- 状态：**Converged**（已通过 `PrescriptionAndAiServicesTest` 与 `MainFlowIntegrationTest` 全部验证）。
