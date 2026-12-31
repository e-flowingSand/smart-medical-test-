# Implementation Plan & Data Model: 004-pharmacist-rx-verify

**Branch**: `feature/004-pharmacist-rx-verify` | **Date**: 2026-12-30 | **Spec**: [spec.md](./spec.md)

## Summary
实现执业药师审方服务、患者脱敏处方码查询接口与药店扫码验真原子核销服务（5 重校验 + 失败报警落库 + 悲观/条件原子更新防并发重取），前端提供患者处方码页与药师/药店工作台。

## Data Model & Contracts
- **`prescription_verifications`**: `id`, `prescription_id`, `rx_code`, `pharmacy_staff_id`, `verified_passed`, `failure_reason(INVALID_SIGNATURE/NOT_APPROVED/EXPIRED/ALREADY_DISPENSED/TRACE_CODE_MISMATCH/VOID)`, `submitted_trace_codes`, `verified_at`
- **API Contracts**:
  - `GET /api/pharmacy/prescriptions/pending` — 药师待审处方列表
  - `POST /api/pharmacy/prescriptions/{id}/review` — 药师审核通过/驳回
  - `GET /api/patient/prescriptions` / `GET /api/patient/prescriptions/{id}` — 患者本人脱敏查看处方与处方码
  - `POST /api/pharmacy/verify` — 药店扫码验真、追溯码比对与原子核销
  - `GET /api/pharmacy/verifications` — 验真成功与报警留痕记录
