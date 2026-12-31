# Implementation Plan & Data Model: 007-ai-rx-compliance-audit

**Branch**: `feature/007-ai-rx-compliance-audit` | **Date**: 2026-12-30 | **Spec**: [spec.md](./spec.md)

## Summary
实现 `RxComplianceService` 与 `RxComplianceHandler`，采用「4 项确定性临床规则引擎 + DeepSeek 脱敏合理用药补充建议」双层架构，产出可落库追溯的 `RxComplianceAudit` 报告，供医生开方前自检与药师审方时复核。

## Data Model & Contracts
- **`rx_compliance_audits`**: `id`, `prescription_id`, `consultation_id`, `operator_id`, `operator_role`, `risk_level(LOW/MEDIUM/HIGH)`, `hard_blocked`, `rule_findings_json`, `ai_comment`, `created_at`
- **API Contract**: `POST /api/compliance/rx-audit`（角色 `DOCTOR`/`PHARMACIST`），`GET /api/compliance/rx-audit/{prescriptionId}`
