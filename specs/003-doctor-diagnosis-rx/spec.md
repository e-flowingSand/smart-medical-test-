# Feature Specification: 医生接诊与开方（003-doctor-diagnosis-rx）

**Feature Branch**: `feature/003-doctor-diagnosis-rx`
**Created**: 2026-12-30
**Status**: Approved (Clarified & Analyzed)
**Input**: 医生查看待接诊队列，依据预问诊摘要与患者沟通；支持不开药结诊、拒诊与线下转诊留痕；医生审核确认后开具电子处方（含电子签章、禁流转药品拦截），处方提交至执业药师审核。

## User Scenarios & Testing *(mandatory)*

### User Story 1 - 医生接诊队列、沟通、拒诊与线下转诊 (Priority: P1)
1. **Given** 医生查看待接诊问诊单，**When** 点击接诊并发送回复，**Then** 状态转为 `IN_PROGRESS`，消息留痕；点击「无用药结诊」生成正式问诊记录。
2. **Given** 病情不适合线上诊疗，**When** 医生填写原因执行拒诊或线下转诊，**Then** 状态转为 `REJECTED` 或 `TRANSFERRED_OFFLINE`，原因写审计日志并通知患者。

### User Story 2 - 医生确认开具电子处方与禁流转拦截 (Priority: P1)
1. **Given** 接诊中且 `doctorConfirmed=true`，所选药品均为允许线上流转药品，**When** 医生开具电子处方，**Then** 生成医师数字签名，状态置为 `PENDING_PHARMACIST` 等待执业药师审核（尚无可用处方码）。
2. **Given** 药品包含麻醉/精神/含特殊管理成分复方制剂/冷藏药品，**When** 提交开方，**Then** 立即拦截返回 `422` 并提示仅限院内线下处理。
3. **Given** 处方被药师驳回（`PHARMACIST_REJECTED`），**When** 医生修改后重新确认提交，**Then** 状态恢复为 `PENDING_PHARMACIST` 并留存修订审计。

## Requirements *(mandatory)*
- **FR-009**: 仅接诊医生本人可操作对应问诊单，拒诊/转诊必须填写非空理由。
- **FR-011**: 电子处方必须显式校验 `doctorConfirmed=true`、药品目录禁流转标记与诊断非空，并生成 HMAC-SHA256 医师电子签名。

## Clarifications (via `/speckit.clarify`)
- **Q1 医生开方后患者是否立即拿到处方码？** → 否，必须经执业药师审核通过后方生成电子处方码（落实任务书「医生确认 + 药师审核」双授权）。
- **Q2 药师驳回后如何流转？** → 处方回退至开方医生名下并展示驳回理由，修改后重新提交审方。

## Success Criteria *(mandatory)*
- **SC-001**: 接诊、不开药结诊、拒诊、线下转诊、正常开方、禁流转药品拦截、药师驳回重提全部单测 100% 通过，覆盖率 ≥80%。
