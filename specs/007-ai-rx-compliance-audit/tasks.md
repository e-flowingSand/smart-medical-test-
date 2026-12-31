# Tasks: 007-ai-rx-compliance-audit

- [x] T001 [US1] 定义 `RxComplianceAudit` 实体并实现 `RxComplianceService` 与 `RxComplianceHandler`（4 类临床硬规则 + DeepSeek 脱敏辅助建议 + 留痕）
- [x] T002 [P] [US1] 编写 `RxComplianceServiceTest.java`（覆盖正常低风险、禁流转硬阻断、重复活性成分、超单日剂量、过敏原冲突、AI 超时降级）
- [x] T003 [P] [US1] 在医生端与药师端界面接入「一键处方合规前置审查」卡片展示

## Convergence Check
- 状态：**Converged**（已通过 `PrescriptionAndAiServicesTest` 与 `MainFlowIntegrationTest` 全部验证）。
