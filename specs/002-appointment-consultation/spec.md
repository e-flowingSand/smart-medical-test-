# Feature Specification: AI 智能导诊、预约挂号与图文问诊（002-appointment-consultation）

**Feature Branch**: `feature/002-appointment-consultation`
**Created**: 2026-12-30
**Status**: Approved (Clarified & Analyzed)
**Input**: 患者经 AI 智能导诊（含急诊高危关键词硬拦截）选科室/医生，支付挂号费后生成挂号记录；支持 7 天号源、提前 2 小时退号、3 次爽约锁 30 天、同时段限挂 1 号；图文问诊提交主诉与图片并生成预问诊摘要；挂号单与问诊单具备清晰状态流转，异常分支含取消、退号、医生拒诊。

## User Scenarios & Testing *(mandatory)*

### User Story 1 - AI 智能导诊与急诊高危拦截 (Priority: P1)
**Acceptance Scenarios**:
1. **Given** 患者输入「发烧三天、咳嗽、咽痛」，**When** 提交导诊，**Then** 返回推荐科室（呼吸内科）、紧迫度、建议就诊时间与免责声明，且 `allowBooking=true`。
2. **Given** 患者输入含「胸痛/意识模糊/大出血/呼吸困难/持续高热」，**When** 提交导诊，**Then** 硬性触发红字急诊警示「请立即前往急诊或拨打 120」，`emergency=true`、`allowBooking=false` 并写审计日志。

### User Story 2 - 预约挂号、支付回调与退号/爽约规则 (Priority: P1)
**Acceptance Scenarios**:
1. **Given** 已过白名单实名且未被锁定的患者选择未来 7 天有余号时段，**When** 创建挂号并完成支付回调，**Then** 号源原子减 1，状态转为 `PAID`。
2. **Given** 距就诊时间 ≥2 小时，**When** 退号，**Then** 状态变更为 `CANCELLED` 并释放号源；若 <2 小时则拒绝退号返回 `409`。
3. **Given** 同一时段重复挂号、号源已满、未实名认证或爽约达 3 次锁定 30 天，**When** 发起挂号，**Then** 明确拦截并返回 `403`/`409`。

### User Story 3 - 图文问诊与预问诊摘要留痕 (Priority: P1)
**Acceptance Scenarios**:
1. **Given** 患者持有本人 `PAID` 挂号单，**When** 提交主诉、既往史、过敏史与脱敏检查图，**Then** 创建 `WAITING_DOCTOR` 问诊单、生成结构化预问诊摘要并留痕。
2. **Given** 挂号单非本人或已取消，**When** 发起问诊，**Then** 返回 `403`/`409` 拦截。

## Requirements *(mandatory)*
- **FR-005**: 本地急诊关键词硬规则先于 DeepSeek 调用执行，命中即阻断普通挂号。
- **FR-006**: 挂号规则表固化 `advanceDays=7`、`cancelHoursBefore=2`、`noShowThreshold=3`、`lockDays=30`、`maxPerSlot=1`。
- **FR-007**: 挂号状态机：`PENDING_PAY → PAID → IN_CONSULTATION → COMPLETED`；异常态：`CANCELLED`、`NO_SHOW`。
- **FR-008**: 问诊状态机：`WAITING_DOCTOR → IN_PROGRESS → COMPLETED / REJECTED / TRANSFERRED_OFFLINE`。

## Clarifications (via `/speckit.clarify`)
- **Q1 急诊词库能否绕过？** → 绝对禁止绕过，前后端双拦截，后端直接拒绝为急诊拦截会话创建普通挂号。
- **Q2 支付回调如何防重？** → 支付回调按 `appointmentId` 幂等处理，已 `PAID` 的单据重复回调返回当前状态不重复扣号。
- **Q3 24 小时超时未接诊？** → 问诊单记录 `createdAt`，医生端展示 24h 倒计时，超期可触发退号释放。

## Success Criteria *(mandatory)*
- **SC-001**: 200 并发「AI 导诊→挂号→支付回调」压测无号源超卖、错误率 <1%、P95 ≤3 秒。
- **SC-002**: 急诊拦截、未实名拦截、2 小时内禁退号、3 次爽约锁 30 天单测 100% 通过。
