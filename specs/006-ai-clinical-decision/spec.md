# Feature Specification: AI 辅助诊疗决策（006-ai-clinical-decision）

**Feature Branch**: `feature/006-ai-clinical-decision`
**Created**: 2026-12-30
**Status**: Approved (Clarified & Analyzed)
**Input**: AI 解析脱敏后的医患对话与预问诊摘要，为执业医生生成结构化病历摘要、鉴别诊断建议与用药参考；每条建议必须标注依据来源；医生人工确认前严禁写入正式病历或处方表。

## User Scenarios & Testing *(mandatory)*
### User Story 1 - 医生触发 AI 结构化病历与带依据来源的诊疗建议（Priority: P1）
1. **Given** 执业医生正在接诊某问诊单，**When** 点击「生成 AI 辅助诊疗建议」，**Then** 后端对主诉、既往史、过敏史与医患消息脱敏后调用 DeepSeek API，返回结构化病历草稿（主诉/现病史/既往史）、鉴别诊断建议及参考用药建议，每条均带 `evidenceSources` 依据来源与「仅作辅助、未经医师确认不得作为处方依据」警示。
2. **Given** AI 已返回辅助诊疗草稿，**When** 查询正式 `prescriptions` 表，**Then** 不会存在任何由 AI 自动创建的处方记录，必须经医生人工填写并 `doctorConfirmed=true` 提交。
3. **Given** 患者或药店角色尝试调用该接口，**When** 请求 `/api/doctor/consultations/{id}/ai-decision`，**Then** 返回 `403 Forbidden`。

## Requirements *(mandatory)*
- **FR-010**: AI 辅助决策接口仅对 `DOCTOR` 开放；输出强制包含 `evidenceSources` 与 `confirmedByDoctor: false`；严禁自动触发开方。

## Clarifications (via `/speckit.clarify`)
- **Q1 依据来源如何标注？** → 每条诊断/检查/用药建议必须引用具体的 `主诉摘录`、`过敏史/既往史` 或 `医患对话消息ID`，避免无源幻觉。
- **Q2 医生是否可修改后采纳？** → 是，医生可在前端将 AI 草稿一键填入编辑框并人工逐字核对修改，最终以医生确认提交内容为准。

## Success Criteria *(mandatory)*
- **SC-001**: 医生正常生成带依据建议、AI 输出不写处方表、非医生角色越权 403、API 降级单测 100% 通过。
