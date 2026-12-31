# Feature Specification: 账号与认证模块（Account & Auth）

**Feature Branch**: `feature/001-account-auth`
**Created**: 2026-12-30
**Status**: Approved (Clarified & Analyzed)
**Input**: 实现账号与认证模块：患者手机号验证码注册登录；统一登录入口按角色跳转；实名认证采用「姓名+身份证号」与医院预置白名单双重校验，未通过白名单不允许发起问诊；医护/药师/药店/管理员白名单初审+复审与违规冻结 90 天；身份数据加密存储、脱敏展示、操作留痕。

## User Scenarios & Testing *(mandatory)*

### User Story 1 - 患者手机验证码注册与统一角色登录 (Priority: P1)
患者通过手机号和短信验证码注册或登录，专业角色（医生/执业药师/药店工作人员/管理员）通过统一入口账密登录并按角色跳转对应工作台。
**Independent Test**: 调用发送验证码与登录接口，验证合法用户获取 JWT 与角色路由，非法输入/过期验证码/越权访问被拒绝。
**Acceptance Scenarios**:
1. **Given** 合法 11 位手机号获取 6 位验证码（5 分钟内有效），**When** 提交验证码登录，**Then** 自动注册/登录返回 JWT、角色 `PATIENT` 与脱敏手机号。
2. **Given** 手机号格式非法或验证码错误/过期，**When** 提交登录，**Then** 返回 `400`/`401` 错误并记录失败次数；连续失败 5 次锁定 15 分钟返回 `429`。
3. **Given** `PATIENT` 携带有效 JWT，**When** 请求 `/api/doctor/**` 或 `/api/admin/**`，**Then** 返回 `403 Forbidden` 并写审计日志。

### User Story 2 - 患者「姓名+身份证号」实名白名单双校验 (Priority: P1)
已登录患者提交姓名与 18 位身份证号，与医院预置实名白名单比对，通过后才允许挂号与图文问诊。
**Independent Test**: 使用预置白名单测试账号与非白名单测试账号分别认证，验证加密落库、脱敏返回、失败锁定及未认证挂号拦截。
**Acceptance Scenarios**:
1. **Given** 姓名与身份证号均匹配预置有效患者白名单，**When** 提交实名认证，**Then** AES 加密存储身份证号、置 `verified=true`，响应仅返回脱敏姓名与脱敏证件号。
2. **Given** 姓名或身份证号不在白名单或不匹配，**When** 提交认证，**Then** 返回 `403`；连续失败 5 次锁定认证 30 分钟；未实名状态下调用挂号/问诊均返回 `403`。

### User Story 3 - 专业人员白名单双审准入与违规退出 (Priority: P2)
管理员对医生、药师、药店人员白名单申请执行初审，信息科负责人执行复审；支持主动注销（当天生效）与违规移出（立即冻结 90 天）。
**Independent Test**: 创建专业人员白名单申请，依次初审、复审通过，再测试违规移出后登录被拒绝。
**Acceptance Scenarios**:
1. **Given** 待审核专业人员申请，**When** 初审通过且复审通过，**Then** 状态转为 `APPROVED`，账号可登录并写入双审审计日志。
2. **Given** 已批准专业人员违规，**When** 管理员违规移出，**Then** 状态转为 `FROZEN`、设置 `frozenUntil = now + 90d`，登录立即返回 `403`。

### Edge Cases
- 重复注册同一手机号：若已存在账号则走登录流程，禁止产生重复用户记录。
- 验证码重用：同一验证码验证通过后立即失效，二次提交返回 `401`。
- 身份证号大小写 `x`/`X`：归一化为大写 `X` 后参与校验位与哈希比对。
- 日志明文检查：任何异常堆栈或审计日志不得输出明文身份证号、手机号、密码或 JWT Secret。

## Requirements *(mandatory)*

### Functional Requirements
- **FR-001**: 支持患者手机号格式校验、6 位验证码生成（有效期 5 分钟，单次有效）与登录/注册。
- **FR-002**: 统一登录接口支持四端 5 类角色（`PATIENT`、`DOCTOR`、`PHARMACIST`、`PHARMACY_STAFF`、`ADMIN`），签发含角色与认证状态的 JWT。
- **FR-003**: 患者实名认证须执行「姓名 + 身份证号」与医院预置白名单双校验，AES 加密存储，接口与页面脱敏展示。
- **FR-004**: 专业人员白名单准入必须经过「初审 + 复审」两阶段，违规移出冻结 90 天，主动注销立即失效。
- **FR-005**: 所有认证、白名单变更、失败锁定与越权访问必须写入 `audit_logs`。

### Key Entities
- **User**: `id`, `phoneEncrypted`, `phoneHash`, `phoneMasked`, `realNameEncrypted`, `realNameMasked`, `idCardEncrypted`, `idCardHash`, `idCardMasked`, `role`, `verified`, `passwordHash`, `status`, `frozenUntil`, `noShowCount`, `bookingLockedUntil`。
- **WhitelistEntry**: `id`, `entryType(PATIENT/STAFF)`, `targetRole`, `realName`, `idCardHash`, `licenseNo`, `status(PENDING_FIRST/PENDING_SECOND/APPROVED/REVOKED/FROZEN)`, `firstReviewerId`, `secondReviewerId`, `frozenUntil`。
- **SmsCodeRecord**: `phoneHash`, `code`, `expiresAt`, `used`, `failCount`, `lockedUntil`。

## Clarifications (via `/speckit.clarify`)
- **Q1 验证码有效期与失败次数？** → 有效期 5 分钟，60 秒内不可重复发送，单次使用后立即作废；连续错误 5 次锁定 15 分钟。
- **Q2 白名单维护责任人？** → 患者白名单由医院管理后台批量导入维护；医护/药师/药店白名单由管理员初审、信息科负责人复审（7 工作日内）。
- **Q3 实名认证失败次数限制？** → 同一账号连续认证失败 5 次锁定 30 分钟，写入审计日志，支持管理员后台复核。
- **Q4 医生/药师账号由谁创建？** → 由管理后台在双审白名单通过后统一创建并分配初始角色，不支持自行注册成为医护角色。

## Success Criteria *(mandatory)*
- **SC-001**: 账号认证、白名单双校验、越权拦截、失败锁定全部正常与异常分支单测通过率 100%，覆盖率 ≥80%。
- **SC-002**: 敏感字段数据库无明文、响应与日志 100% 脱敏。
