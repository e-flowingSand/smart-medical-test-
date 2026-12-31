# Implementation Plan & Data Model: 006-ai-clinical-decision

**Branch**: `feature/006-ai-clinical-decision` | **Date**: 2026-12-30 | **Spec**: [spec.md](./spec.md)

## Summary
实现 `AiDecisionService` 与 `DoctorHandler` 端点 `POST /api/doctor/consultations/{id}/ai-decision`，汇聚脱敏预问诊与医患对话调用 `DeepSeekClient`（附降级结构化解析器），返回带 `evidenceSources` 和 `confirmedByDoctor=false` 的草稿建议并记录至 `ai_consultation_logs`。

## API Contract
- `POST /api/doctor/consultations/{id}/ai-decision`（角色 `DOCTOR`）：返回 `{ structuredRecord, diagnosticSuggestions[{ name, confidence, evidenceSources }], medicationReferences[{ name, note, evidenceSources }], confirmedByDoctor: false, disclaimer }`
