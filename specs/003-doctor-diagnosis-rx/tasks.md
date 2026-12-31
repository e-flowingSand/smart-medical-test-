# Tasks: 003-doctor-diagnosis-rx

- [x] T001 [US1] 实现 `DoctorConsultationService` 与 `DoctorHandler`（待接诊队列、接诊、结诊、拒诊/转诊留痕与本人权限校验）
- [x] T002 [US2] 定义 `Drug`、`Prescription`、`PrescriptionItem` 实体并实现 `PrescriptionService`（禁流转拦截、医师 HMAC 签名、待药师审核流转与驳回重提）
- [x] T003 [P] [US1/US2] 编写 `PrescriptionServiceTest.java`（覆盖正常开方、4 类禁流转拦截、未确认拦截、非接诊医生越权、拒诊无理由报错、驳回重提）
- [x] T004 [P] [US1/US2] 实现医生端 `DoctorWorkbenchView.vue`（队列、对话、拒诊/转诊弹窗、开方与禁流转提示）

## Convergence Check
- 状态：**Converged**（已通过 `PrescriptionAndAiServicesTest` 与 `MainFlowIntegrationTest` 全部验证）。
