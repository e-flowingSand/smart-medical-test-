# Feature Specification: AI 健康咨询与随访智能体（005-ai-health-agent）

**Feature Branch**: `feature/005-ai-health-agent`
**Created**: 2026-12-30
**Status**: Approved (Clarified & Analyzed)
**Input**: 基于患者脱敏问诊记录与处方数据，通过环境变量读取 `DEEPSEEK_API_KEY` 调用 DeepSeek API 提供用药指导与健康随访建议；AI 只做辅助，每轮强制显示并要求确认免责声明，限制每日免费 5 次、单会话最多 20 轮，急症与越界开药/下诊断请求强制拦截转人工，全程对话留痕。

## User Scenarios & Testing *(mandatory)*
### User Story 1 - 脱敏上下文用药指导与随访（Priority: P1）
1. **Given** 患者确认免责声明且当日次数 <5、当前会话轮次 <20，**When** 发送随访/用药问题，**Then** 后端对关联问诊/处方摘要执行隐私脱敏后调用 DeepSeek API，返回科普/用药建议并固定附带「仅供参考，以医生诊断为准」，对话落库留痕。
2. **Given** 患者未确认免责声明，**When** 发送消息，**Then** 返回 `400` 拒绝调用模型。
3. **Given** 患者当日已满 5 次或当前会话满 20 轮，**When** 继续提问，**Then** 返回 `429` 配额超限提示。

### User Story 2 - 急诊高危与越界诊疗硬拦截（Priority: P1）
1. **Given** 患者输入急诊高危关键词（胸痛/意识模糊/大出血/呼吸困难/持续高热）或要求「给我直接开处方/下确诊结论」，**When** 提交咨询，**Then** 本地安全护栏直接拦截并返回转急诊/转人工医生提示，且写入拦截审计日志。

## Requirements *(mandatory)*
- **FR-015**: 严禁硬编码 `DEEPSEEK_API_KEY`，仅通过环境变量读取；上游请求体严禁携带明文姓名/手机号/身份证号；模型不可达时返回安全降级提示。

## Clarifications (via `/speckit.clarify`)
- **Q1 5 次/天按会话还是按次计？** → 按独立咨询会话/开启次数计（每日最多创建 5 次免费咨询会话，每次会话最多 20 轮问答，零点重置）。
- **Q2 没关联问诊记录能否咨询科普？** → 允许，但同样受 5 次/天、20 轮/次、免责声明与越界拦截约束。

## Success Criteria *(mandatory)*
- **SC-001**: 正常脱敏咨询、未确认免责、超 5 次/20 轮配额、越界开药/急诊拦截、DeepSeek 超时降级单测 100% 通过。
