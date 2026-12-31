# Implementation Plan & Data Model: 002-appointment-consultation

**Branch**: `feature/002-appointment-consultation` | **Date**: 2026-12-30 | **Spec**: [spec.md](./spec.md)

## Summary
实现 `TriageService`（急诊硬拦截 + DeepSeek 脱敏分诊与规则兜底）、`AppointmentService`（原子号源扣减、7天/2h/3次爽约30天规则引擎、幂等支付回调）与 `ConsultationService`（图文问诊与预问诊摘要留痕），前端提供患者端导诊、挂号与问诊页面。

## Constitution Check
- `C-01`/`C-07`: 急诊关键词本地硬拦截 + 常驻免责声明 — PASS
- `C-02`: 强校验 `user.verified == true` — PASS
- `C-04`: 覆盖所有规则与并发异常单测，覆盖率 ≥80% — PASS
- `C-05`: 送入 DeepSeek 的症状先脱敏，过程全留痕 — PASS

## Data Model & Contracts
- **`schedule_slots`**: `id`, `doctor_id`, `department`, `slot_date`, `time_period`, `start_time`, `total_quota`, `remaining_quota`, `fee`, `version`(乐观锁)
- **`appointments`**: `id`, `appointment_no`, `patient_id`, `doctor_id`, `slot_id`, `status(PENDING_PAY/PAID/CANCELLED/NO_SHOW/COMPLETED)`, `fee`, `paid_at`, `cancel_reason`
- **`consultations`**: `id`, `appointment_id(UNIQUE)`, `patient_id`, `doctor_id`, `chief_complaint`, `medical_history`, `allergy_history`, `attachment_urls`, `pre_triage_summary`, `status`, `reject_reason`
- **`consultation_messages`**: `id`, `consultation_id`, `sender_id`, `sender_role`, `content`, `created_at`
- **API Contracts**:
  - `POST /api/triage/analyze` — AI 导诊与急诊拦截
  - `GET /api/appointments/slots` — 查询未来 7 天排班号源
  - `POST /api/appointments` — 创建挂号单
  - `POST /api/appointments/{id}/pay-callback` — 幂等支付回调
  - `POST /api/appointments/{id}/cancel` — 提前 ≥2h 退号
  - `POST /api/appointments/{id}/no-show` — 爽约登记（累计 3 次锁 30 天）
  - `POST /api/consultations` / `GET /api/consultations/my` / `POST /api/consultations/{id}/messages`
