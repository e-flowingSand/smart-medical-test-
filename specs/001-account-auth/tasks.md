# Tasks: 账号与认证模块（001-account-auth）

**Input**: `specs/001-account-auth/{spec.md, plan.md, data-model.md}`

## Phase 1: 数据模型与安全基础
- [x] T001 [US1] 定义 `User`、`WhitelistEntry`、`SmsCode`、`AuditLog` 实体与数据库迁移脚本 `backend/src/main/resources/db/migration/V1__init_schema.sql`
- [x] T002 [P] [US2] 实现 `PrivacyCryptoService`（AES 加密、SHA-256 哈希、姓名/手机号/身份证脱敏）及单元测试 `PrivacyCryptoServiceTest.java`
- [x] T003 [P] [US1] 实现 `JwtService` 与角色鉴权拦截器（环境变量读取 `JWT_SECRET`，RBAC 越权拦截写审计日志）及单测

## Phase 2: 认证与白名单核心服务
- [x] T004 [US1] 实现 `AuthService` 与 `AuthHandler`（短信验证码发送、患者注册登录、重复注册复用、5 次错误锁定 15 分钟、专业角色账密登录与冻结检查）
- [x] T005 [US1] 编写 `AuthServiceTest.java`（覆盖正常登录、手机号格式错、验证码过期/重用、重复注册、失败锁定、冻结账号登录）
- [x] T006 [US2] 实现 `WhitelistService` 与实名认证接口（姓名+身份证双校验、加密落库、5 次失败锁定 30 分钟、未认证拦截问诊）
- [x] T007 [US3] 实现 `AdminWhitelistHandler`（初审+复审双审、主动注销、违规移出冻结 90 天、全留痕审计）及 `WhitelistServiceTest.java`

## Phase 3: 前端界面与路由守卫
- [x] T008 [P] [US1] 实现 `frontend/src/stores/auth.ts`、`router/index.ts`（四端路由守卫）与 `LoginView.vue`
- [x] T009 [P] [US2] 实现 `PatientVerifyView.vue` 与 `AdminWhitelistView.vue` 及前端组件测试

## Convergence Check（`/speckit.converge`）
- 状态：**Converged**（已核对全部 FR-001~FR-005、US-01~US-03、6 类异常分支单测及 C-02/C-05 合规要求，无未闭合缺口）。
