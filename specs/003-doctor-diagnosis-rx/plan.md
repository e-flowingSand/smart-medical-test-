# Implementation Plan & Data Model: 003-doctor-diagnosis-rx

**Branch**: `feature/003-doctor-diagnosis-rx` | **Date**: 2026-12-30 | **Spec**: [spec.md](./spec.md)

## Summary
实现医生接诊工作台接口（待接诊队列、接诊、消息沟通、结诊/拒诊/线下转诊）与电子处方开具服务（药品目录禁流转校验、HMAC-SHA256 医师签名、待药师审核流转与驳回重提）。

## Constitution Check
- `C-01` 强制 `doctorConfirmed=true` 且开方后流转至药师审核 — PASS
- `C-07` 四类禁流转药品硬拦截 — PASS
- `C-04` 正常与异常分支单测覆盖 ≥80% — PASS

## Data Model & Contracts
- **`drugs`**: `id`, `drug_code`, `drug_name`, `specification`, `category(NORMAL/NARCOTIC/PSYCHOTROPIC/SPECIAL_COMPOUND/COLD_CHAIN)`, `online_transfer_allowed`, `max_daily_dose`, `active_ingredient`, `allergy_tag`
- **`prescriptions`**: `id`, `rx_no`, `consultation_id`, `patient_id`, `doctor_id`, `diagnosis`, `doctor_confirmed`, `doctor_signature`, `pharmacist_id`, `pharmacist_comment`, `pharmacist_reviewed_at`, `rx_code`, `watermark_text`, `status(PENDING_PHARMACIST/APPROVED/PHARMACIST_REJECTED/DISPENSED/EXPIRED/VOID)`, `expires_at`
- **`prescription_items`**: `id`, `prescription_id`, `drug_code`, `drug_name`, `specification`, `dosage`, `frequency`, `days`, `quantity`, `expected_trace_code`
- **API Contracts**:
  - `GET /api/doctor/consultations` — 医生接诊队列
  - `POST /api/doctor/consultations/{id}/accept` — 接诊
  - `POST /api/doctor/consultations/{id}/complete` — 无用药/正常结诊
  - `POST /api/doctor/consultations/{id}/reject` — 拒诊或线下转诊（必填原因）
  - `GET /api/drugs` — 查询院内药品目录（含禁流转标记）
  - `POST /api/doctor/prescriptions` — 医生确认开具电子处方
  - `PUT /api/doctor/prescriptions/{id}/resubmit` — 药师驳回后修改重提
