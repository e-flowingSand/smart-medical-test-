# Tasks: 005-ai-health-agent

- [x] T001 [US1] 实现 `DeepSeekClient`（环境变量读取密钥、超时与降级兜底、严禁日志打印密钥）
- [x] T002 [US1/US2] 定义 `AiConsultationLog` 实体并实现 `AiConsultService` 与 `AiConsultHandler`（脱敏拼接、免责声明、5次/20轮限额、急症与越界拦截、留痕）
- [x] T003 [P] [US1/US2] 编写 `AiConsultServiceTest.java`（覆盖正常对话、脱敏校验、未确认免责、超 5 次/超 20 轮、急症/越界拦截、API 异常降级）
- [x] T004 [P] [US1] 实现患者端 `AiConsultView.vue`（免责勾选框、配额显示、红字拦截提示与对话流）

## Convergence Check
- 状态：**Converged**（已通过 `PrescriptionAndAiServicesTest` 与 `MainFlowIntegrationTest` 全部验证）。
