# Implementation Plan & Data Model: 005-ai-health-agent

**Branch**: `feature/005-ai-health-agent` | **Date**: 2026-12-30 | **Spec**: [spec.md](./spec.md)

## Summary
封装统一 `DeepSeekClient`（从环境变量读取 `DEEPSEEK_API_KEY`/`DEEPSEEK_BASE_URL`/`DEEPSEEK_MODEL`，超时 8 秒并支持降级）与 `AiConsultService`（前置脱敏、免责检查、5 次/天 & 20 轮/次配额、越界与急症护栏、留痕落库）。

## Data Model & Contracts
- **`ai_consultation_logs`**: `id`, `user_id`, `consultation_id`, `session_id`, `scene(TRIAGE/HEALTH_AGENT/CLINICAL_DECISION/RX_AUDIT)`, `round_no`, `masked_prompt`, `ai_response`, `intercepted`, `intercept_reason`, `disclaimer_accepted`, `model_used`, `created_at`
- **API Contracts**:
  - `POST /api/ai/health-consult` — 发起/继续 AI 健康咨询（要求 `disclaimerAccepted=true`）
  - `GET /api/ai/health-consult/history` — 查询本人咨询历史与当日剩余配额
