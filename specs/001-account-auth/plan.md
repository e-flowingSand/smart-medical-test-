# Implementation Plan: 账号与认证模块（001-account-auth）

**Branch**: `feature/001-account-auth` | **Date**: 2026-12-30 | **Spec**: [spec.md](./spec.md)

## Summary
基于 Spring Boot 3 + Java 17 + MySQL 8 构建账号认证、JWT 角色鉴权、患者实名白名单双校验与专业人员双审白名单服务；前端基于 Vue 3 + Pinia + Vue Router 4 实现统一登录页、路由守卫与实名认证页。

## Technical Context
- **Language/Version**: Java 17（后端）、TypeScript/JavaScript + Vue 3（前端）
- **Primary Dependencies**: Spring Boot 3.2、Spring Web、Spring Data JPA、MySQL Connector、JJWT、BCrypt、Vite 5、Pinia、Vue Router 4、Tailwind CSS
- **Storage**: MySQL 8.0（库 `yyj_med`），单元测试使用 H2 内存库隔离验证
- **Testing**: JUnit 5 + Mockito + MockMvc + JaCoCo（≥80%）；Vitest（前端）
- **Constraints**: 隐私字段 AES-256 加密落库 + 统一脱敏输出；密钥走环境变量；审计全留痕

## Constitution Check
- `C-01` 适用（角色边界确保仅医生/药师可调用诊疗接口）— PASS
- `C-02` 强制患者白名单双校验与未实名阻断问诊 — PASS
- `C-03` 规约与代码同分支演进 — PASS
- `C-04` 每个任务配套单元测试并覆盖 6 类异常分支，目标覆盖率 ≥80% — PASS
- `C-05` 隐私最小化、AES 加密、脱敏展示、审计留痕、零硬编码密钥 — PASS
- `C-06` 遵循 8 步规约循环 — PASS
- `C-07` 违规冻结 90 天与双审合规不可绕过 — PASS

## Project Structure
- `backend/src/main/java/com/smarthealth/handler/AuthHandler.java`, `AdminWhitelistHandler.java`
- `backend/src/main/java/com/smarthealth/service/AuthService.java`, `WhitelistService.java`, `JwtService.java`, `PrivacyCryptoService.java`, `AuditLogService.java`
- `backend/src/main/java/com/smarthealth/model/User.java`, `WhitelistEntry.java`, `SmsCode.java`, `AuditLog.java`
- `frontend/src/views/LoginView.vue`, `frontend/src/views/patient/PatientVerifyView.vue`, `frontend/src/views/admin/AdminWhitelistView.vue`
- `frontend/src/stores/auth.ts`, `frontend/src/router/index.ts`
