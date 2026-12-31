# Feature Specification: 药师审核、电子处方码与药店扫码验真（004-pharmacist-rx-verify）

**Feature Branch**: `feature/004-pharmacist-rx-verify`
**Created**: 2026-12-30
**Status**: Approved (Clarified & Analyzed)
**Input**: 执业药师审核待审电子处方（通过后生成一号一码电子处方码、数字签名、72 小时有效期与防伪水印；驳回须填理由）；患者脱敏查看本人处方码；药店扫码验真（校验签名有效性、药师审核状态、72h 有效期、处方编号、是否已取药及药品追溯码逐项比对），通过则原子核销取药，失败标红报警并全留痕。

## User Scenarios & Testing *(mandatory)*

### User Story 1 - 执业药师处方审核与电子处方码签发 (Priority: P1)
1. **Given** 处方状态为 `PENDING_PHARMACIST`，**When** 执业药师审核通过，**Then** 状态转为 `APPROVED`，签发唯一电子处方码、组合数字签名、防伪水印及 `expiresAt = now + 72h`。
2. **Given** 药师认为用药不合理，**When** 填写理由点击驳回，**Then** 状态转为 `PHARMACIST_REJECTED`，不生成处方码并留痕。

### User Story 2 - 患者脱敏查看电子处方码 (Priority: P1)
1. **Given** 处方为本人所有且状态为 `APPROVED`，**When** 患者查看详情，**Then** 脱敏展示姓名/身份证号并展示处方编号、医院、开方医生、审方药师、药品明细、72h 有效期、防伪水印与处方码。
2. **Given** 非本人查看或处方未通过药师审方，**When** 请求详情/处方码，**Then** 返回 `403` 或隐藏不可用处方码。

### User Story 3 - 药店扫码验真、追溯码比对与核销防重取 (Priority: P1)
1. **Given** 有效处方码、正确签名、状态 `APPROVED`、未超 72h 且药品追溯码逐项匹配，**When** 药店扫码核销，**Then** 事务内原子置状态为 `DISPENSED`，返回验真通过凭证并写入 `prescription_verifications`。
2. **Given** 处方签名被篡改 / 未过药师审核 / 已过期（>72h）/ 已被核销取药 / 药品追溯码不符，**When** 扫码验真，**Then** 返回 `422` 标红报警并写失败原因代码至 `prescription_verifications` 与 `audit_logs`。

## Requirements *(mandatory)*
- **FR-012**: 仅 `PHARMACIST` 可执行处方审核，驳回原因必填。
- **FR-013**: 患者查看处方强制隐私脱敏与归属校验。
- **FR-014**: 药店核销必须使用数据库条件更新/锁机制防止 100 并发下同一处方码被重复核销。

## Clarifications (via `/speckit.clarify`)
- **Q1 过期处方如何判定？** → 验真时实时比较 `now.isAfter(expiresAt)`，若过期同步将状态更新为 `EXPIRED` 并拒绝核销。
- **Q2 追溯码比对粒度？** → 逐项比对处方明细中每条药品的 `expectedTraceCode` 与扫码上传的 `traceCodes`，任一项缺失或不匹配即触发 `TRACE_CODE_MISMATCH` 标红报警。

## Success Criteria *(mandatory)*
- **SC-001**: 100 并发处方扫码验真压测无重复核销、错误率受控、P95 ≤3 秒。
- **SC-002**: 药师通过/驳回、篡改签名、过期、重取、追溯码不符、越权查看单测 100% 通过。
