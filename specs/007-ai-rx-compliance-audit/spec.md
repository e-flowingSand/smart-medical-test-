# Feature Specification: AI 处方合规前置审查（007-ai-rx-compliance-audit · 迭代二创新功能）

**Feature Branch**: `feature/007-ai-rx-compliance-audit`
**Created**: 2026-12-30
**Status**: Approved (Clarified & Analyzed)
**Input**: 作为迭代二/三自选创新功能，在医生开方与执业药师审方环节引入「确定性临床规则引擎 + DeepSeek AI 合理用药辅助审查」，前置拦截禁流转药品、重复活性成分、超单日最大剂量与患者过敏原冲突，输出风险等级（LOW/MEDIUM/HIGH）、逐条依据并归档留痕，切实降低药师驳回率与用药安全隐患。

## 选型价值说明（答辩创新点）
- **为什么选它**：互联网诊疗中医生开方快、药师审方压力大，单纯靠人工容易漏检隐蔽的同成分复方叠加、过敏史冲突或超日剂量。
- **解决什么痛点**：通过「硬规则兜底 + AI 合理用药提示」双层防线，将医疗合规检查前移至开方前与审方中；硬规则零幻觉，AI 辅助解释依据，最终决策仍归属医生与执业药师。

## User Scenarios & Testing *(mandatory)*
### User Story 1 - 确定性规则 + AI 合理用药前置审查（Priority: P1）
1. **Given** 处方药品均合法、无重复成分、未超单日最大剂量且与患者过敏史无冲突，**When** 触发处方合规审查，**Then** 返回 `riskLevel: "LOW"`、审查报告 ID 与免责声明。
2. **Given** 处方含禁流转药品、重复活性成分（如两种含对乙酰氨基酚药品）、超单日最大剂量或命中患者过敏史（如青霉素过敏开具阿莫西林），**When** 触发审查，**Then** 返回 `riskLevel: "HIGH"`（禁流转同时置 `hardBlocked: true`），逐条列出违规药品、规则编号与修改建议并落库留痕。

## Requirements *(mandatory)*
- **FR-016**: 规则引擎必须确定性检测 4 类风险：① 禁流转药品（硬阻断）；② 活性成分重复；③ 超单日最大剂量；④ 患者过敏原冲突；AI 审查作为补充说明且脱敏调用、超时自动降级为纯规则结果。

## Clarifications (via `/speckit.clarify`)
- **Q1 AI 审查结果能否直接放行高危处方？** → 绝对禁止！硬规则判定的 `hardBlocked=true` 不可绕过；一般 `MEDIUM`/`HIGH` 告警须医生/药师填写人工复核意见留痕。

## Success Criteria *(mandatory)*
- **SC-001**: 4 类风险场景 + 正常低风险 + 降级单测 100% 通过，覆盖率 ≥80%。
