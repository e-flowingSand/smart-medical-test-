# Tasks: 004-pharmacist-rx-verify

- [x] T001 [US1] 实现 `PharmacistReviewService`（审方通过生成一号一码 + HMAC 签章 + 72h 有效期 + 防伪水印；驳回必填理由）
- [x] T002 [US2] 实现患者脱敏处方查看接口与越权拦截
- [x] T003 [US3] 定义 `PrescriptionVerification` 实体并实现 `PrescriptionVerifyService` 与 `PharmacyHandler`（5 重校验、原子核销防重取、失败报警留痕）
- [x] T004 [P] [US1/2/3] 编写 `PrescriptionVerifyServiceTest.java`（覆盖药师通过/驳回、非药师越权、签名篡改、过期、重取、追溯码不符、正常核销）
- [x] T005 [P] [US2/3] 实现 `PatientPrescriptionsView.vue` 与 `PharmacyWorkbenchView.vue`

## Convergence Check
- 状态：**Converged**（已通过 `PrescriptionAndAiServicesTest` 与 `MainFlowIntegrationTest` 全部验证）。
