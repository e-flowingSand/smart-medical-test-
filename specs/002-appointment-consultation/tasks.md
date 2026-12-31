# Tasks: 002-appointment-consultation

- [x] T001 [US1] 实现 `TriageService` 与 `TriageHandler`（急诊关键词硬拦截 + DeepSeek 脱敏分诊 + 规则兜底 + 审计留痕）
- [x] T002 [P] [US1] 编写 `TriageServiceTest.java`（覆盖 5 类急诊关键词拦截、普通症状推荐、空输入报错、DeepSeek 降级）
- [x] T003 [US2] 定义 `ScheduleSlot`、`Appointment` 实体并实现 `AppointmentService` 与 `AppointmentHandler`（白名单检查、7天窗口、同段限1号、乐观锁扣号、幂等支付、2h 退号、3次爽约锁 30 天）
- [x] T004 [P] [US2] 编写 `AppointmentServiceTest.java`（覆盖未实名、超7天、重复挂号、不足2h退号、爽约锁定 30 天）
- [x] T005 [US3] 定义 `Consultation`、`ConsultationMessage` 实体并实现 `ConsultationService` 与 `ConsultationHandler`（预问诊摘要与消息留痕）
- [x] T006 [P] [US3] 编写 `ConsultationServiceTest.java` 与前端 `TriageView.vue`/`AppointmentView.vue`/`ConsultationView.vue`

## Convergence Check
- 状态：**Converged**（已通过 `TriageAppointmentConsultationTest`、`MainFlowIntegrationTest` 与前端 Vitest 测试验证）。
